import { expect, test, type Page } from '@playwright/test';
import { getDemoAccount } from './demoAccounts';

const MOBILE_WIDTHS = [320, 390];
const VIEWPORT_HEIGHT = 844;

const PUBLIC_ROUTES = [
  '/',
  '/tanks',
  '/cuts',
  '/access',
  '/accounts',
  '/privacy',
  '/terms',
  '/transparency',
  '/does-not-exist'
];

async function nextPaint(page: Page) {
  await page.evaluate(
    () =>
      new Promise<void>((resolve) => {
        requestAnimationFrame(() => requestAnimationFrame(() => resolve()));
      })
  );
}

async function settle(page: Page) {
  await page.locator('main').waitFor();
  await page.evaluate(async () => {
    await document.fonts.ready;
  });
  await page.waitForFunction(() => document.querySelectorAll('.skeleton').length === 0, null, {
    timeout: 10_000
  });
  await nextPaint(page);
}

async function auditLayout(page: Page, label: string) {
  const issues = await page.evaluate(() => {
    const out: string[] = [];
    const viewportWidth = document.documentElement.clientWidth;
    const excludedSelector = '.leaflet-container, .table-scroll, svg, canvas, .skip-link';
    const visible = (el: Element) => {
      const rect = el.getBoundingClientRect();
      const style = getComputedStyle(el);
      return (
        rect.width > 0 &&
        rect.height > 0 &&
        style.display !== 'none' &&
        style.visibility !== 'hidden'
      );
    };
    const describe = (el: Element) => {
      const rect = el.getBoundingClientRect();
      const className =
        typeof (el as HTMLElement).className === 'string'
          ? (el as HTMLElement).className.trim().split(/\s+/).filter(Boolean).join('.')
          : '';
      const selector = `${el.tagName.toLowerCase()}${className ? `.${className}` : ''}`;
      const text = (el.textContent ?? '').replace(/\s+/g, ' ').trim().slice(0, 60);
      return `${selector} [x=${Math.round(rect.left)}..${Math.round(rect.right)} w=${Math.round(rect.width)}] "${text}"`;
    };

    if (document.documentElement.scrollWidth > viewportWidth + 1) {
      out.push(
        `document overflows horizontally: scrollWidth=${document.documentElement.scrollWidth} viewport=${viewportWidth}`
      );
    }
    if (document.body.scrollWidth > viewportWidth + 1) {
      out.push(`body overflows horizontally: scrollWidth=${document.body.scrollWidth}`);
    }

    const controlSelector =
      'button, a[href], [role="button"], input:not([type="hidden"]), select, textarea';
    for (const el of document.querySelectorAll(controlSelector)) {
      if (!visible(el) || el.closest(excludedSelector)) continue;
      const rect = el.getBoundingClientRect();
      if (rect.left < -1 || rect.right > viewportWidth + 1) {
        out.push(`control outside viewport: ${describe(el)}`);
      }
      const style = getComputedStyle(el);
      const clipsX = ['hidden', 'clip'].includes(style.overflowX);
      const clipsY = ['hidden', 'clip'].includes(style.overflowY);
      if (
        el.clientWidth > 0 &&
        ((clipsX && el.scrollWidth > el.clientWidth + 1) ||
          (clipsY && el.scrollHeight > el.clientHeight + 1))
      ) {
        out.push(`control clipped: ${describe(el)}`);
      }
      const card = el.closest('.card');
      if (card) {
        const cardRect = card.getBoundingClientRect();
        if (rect.left < cardRect.left - 1 || rect.right > cardRect.right + 1) {
          out.push(`control protrudes from card: ${describe(el)}`);
        }
      }
    }

    for (const el of document.querySelectorAll('body *')) {
      if (!visible(el) || el.closest(excludedSelector)) continue;
      const tag = el.tagName.toLowerCase();
      if (['script', 'style', 'noscript', 'option'].includes(tag)) continue;
      const rect = el.getBoundingClientRect();
      if (rect.left < -1 || rect.right > viewportWidth + 1) {
        out.push(`element outside viewport: ${describe(el)}`);
      }
      if (!(el.textContent ?? '').trim()) continue;
      const style = getComputedStyle(el);
      const clipsX = ['hidden', 'clip'].includes(style.overflowX);
      const clipsY = ['hidden', 'clip'].includes(style.overflowY);
      const nowrap = style.whiteSpace === 'nowrap';
      if (el.clientWidth > 0 && el.clientHeight > 0) {
        if ((nowrap || clipsX) && el.scrollWidth > el.clientWidth + 1) {
          out.push(`text overflows width: ${describe(el)}`);
        }
        if (clipsY && el.scrollHeight > el.clientHeight + 1) {
          out.push(`text overflows height: ${describe(el)}`);
        }
        if (el.children.length === 0 && el.scrollWidth > el.clientWidth + 1) {
          out.push(`text overflows element: ${describe(el)}`);
        }
      }
    }

    return Array.from(new Set(out));
  });
  expect(issues, `${label}\n${issues.join('\n')}`).toEqual([]);
}

async function login(page: Page, email: string, password: string) {
  await page.goto('/access');
  await page.getByLabel('Correo electrónico o DNI').fill(email);
  await page.getByLabel('Contraseña', { exact: true }).fill(password);
  await page.getByRole('button', { name: 'Iniciar sesión' }).click();
  await page.waitForURL((url) => url.pathname !== '/access' && url.pathname !== '/login');
}

async function auditRoutes(page: Page, routes: string[], label: string) {
  for (const width of MOBILE_WIDTHS) {
    await page.setViewportSize({ width, height: VIEWPORT_HEIGHT });
    for (const path of routes) {
      await page.goto(path);
      await settle(page);
      await auditLayout(page, `${label} ${path} at ${width}px`);
    }
    await page.goto(routes[0]);
    await settle(page);
    await page.locator('.menu-toggle').click();
    await expect(page.locator('.mobile-drawer')).toHaveClass(/open/);
    await nextPaint(page);
    await auditLayout(page, `${label} ${routes[0]} mobile drawer open at ${width}px`);
    await page.locator('.menu-toggle').click();
    await expect(page.locator('.mobile-drawer')).not.toHaveClass(/open/);
  }
}

test('public views fit mobile viewports without clipped controls or truncated text', async ({
  page
}) => {
  await auditRoutes(page, PUBLIC_ROUTES, 'guest');
});

test('citizen view, notice panel, and complaint rows fit mobile viewports', async ({ page }) => {
  const citizen = getDemoAccount('citizen');
  await login(page, citizen.email, citizen.password);
  await expect(page.getByRole('heading', { name: 'Nuevo reclamo' })).toBeVisible();

  const categorySelect = page.getByLabel('Categoría');
  await expect(categorySelect.locator('option')).not.toHaveCount(1);
  const categoryValue = await categorySelect.locator('option').nth(1).getAttribute('value');
  await categorySelect.selectOption(categoryValue!);
  await page
    .getByLabel('Descripción del problema')
    .fill(`Prueba mobile responsive ${Date.now()}`);
  await page.getByRole('button', { name: 'Enviar reclamo' }).click();
  await expect(page.getByText('Reclamo registrado.')).toBeVisible();

  await auditRoutes(page, ['/citizen'], 'citizen');

  for (const width of MOBILE_WIDTHS) {
    await page.setViewportSize({ width, height: VIEWPORT_HEIGHT });
    await page.goto('/citizen');
    await settle(page);
    await expect(page.locator('.notice-trigger')).toBeVisible();
    await page.locator('.notice-trigger').click();
    await expect(page.locator('.notice-panel')).toBeVisible();
    await nextPaint(page);
    await auditLayout(page, `citizen notice panel open at ${width}px`);
    await page.keyboard.press('Escape');
    await expect(page.locator('.notice-panel')).toHaveCount(0);
  }
});

test('admin views fit mobile viewports', async ({ page }) => {
  const admin = getDemoAccount('admin');
  await login(page, admin.email, admin.password);
  await expect(page.getByRole('heading', { name: 'Administración del sistema' })).toBeVisible();
  await auditRoutes(page, ['/admin', '/operator', '/crew', '/citizen'], 'admin');
});

test('operator view fits mobile viewports', async ({ page }) => {
  const operator = getDemoAccount('operator');
  await login(page, operator.email, operator.password);
  await expect(page.getByRole('heading', { name: 'Panel operativo' })).toBeVisible();
  await auditRoutes(page, ['/operator', '/operator/flows'], 'operator');
});

test('crew view fits mobile viewports', async ({ page }) => {
  const crew = getDemoAccount('crew');
  await login(page, crew.email, crew.password);
  await expect(page.getByRole('heading', { name: 'Asignaciones de cuadrilla' })).toBeVisible();
  await auditRoutes(page, ['/crew'], 'crew');
});

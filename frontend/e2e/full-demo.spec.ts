import AxeBuilder from '@axe-core/playwright';
import { expect, test, type Page } from '@playwright/test';
import { getDemoAccount } from './demoAccounts';

async function checkWcag(page: Page, label: string) {
  await page.waitForTimeout(450);
  const results = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21aa', 'wcag22aa'])
    .exclude('.leaflet-container')
    .analyze();
  const severe = results.violations.filter(
    (v) => v.impact === 'critical' || v.impact === 'serious'
  );
  expect(severe, `${label}: ${JSON.stringify(severe, null, 2)}`).toEqual([]);
}

async function login(page: Page, email: string, password: string) {
  await page.goto('/login');
  await page.getByLabel('Correo electrónico o DNI').fill(email);
  await page.getByLabel('Contraseña', { exact: true }).fill(password);
  await page.getByRole('button', { name: 'Iniciar sesión' }).click();
}

async function openProfileMenu(page: Page) {
  await page.locator('.profile-trigger').click();
}

async function logout(page: Page) {
  await openProfileMenu(page);
  await page.getByRole('menuitem', { name: 'Cerrar sesión' }).click();
  await expect(page.getByRole('link', { name: 'Ingresar' }).first()).toBeVisible();
}

test('full multi-role municipal workflow across citizen, admin, operator, and crew', async ({
  page
}) => {
  test.setTimeout(60_000);
  const uniqueDescription = `Baja presion E2E ${Date.now()}`;

  const citizen = getDemoAccount('citizen');
  const admin = getDemoAccount('admin');
  const operator = getDemoAccount('operator');
  const crew = getDemoAccount('crew');

  await login(page, citizen.email, citizen.password);
  await expect(page.getByRole('heading', { name: 'Nuevo reclamo' })).toBeVisible();
  await checkWcag(page, '/citizen');

  const select = page.getByLabel('Categoría');
  await expect(select.locator('option')).not.toHaveCount(1);
  const firstValue = await select.locator('option').nth(1).getAttribute('value');
  await select.selectOption(firstValue!);
  await page.getByLabel('Descripción del problema').fill(uniqueDescription);
  await page.getByRole('button', { name: 'Enviar reclamo' }).click();
  await expect(page.getByText('Reclamo registrado.')).toBeVisible();
  await expect(page.getByText(uniqueDescription).first()).toBeVisible();
  await logout(page);

  await login(page, admin.email, admin.password);
  await expect(page.getByRole('heading', { name: 'Administración del sistema' })).toBeVisible();
  await expect(page.getByText('Nivel crítico de reserva')).toBeVisible();
  await checkWcag(page, '/admin');

  await page.getByLabel('Escenario').selectOption('TANK_DRAIN');
  const tankSelect = page.getByLabel('Tanque objetivo (opcional)');
  await expect(tankSelect.locator('option[value="ST-T01"]')).toHaveCount(1);
  await tankSelect.selectOption('ST-T01');
  await page.getByRole('button', { name: 'Aplicar escenario' }).click();
  await page.getByRole('button', { name: 'Ejecutar lectura' }).click();
  await expect(page.getByText(/Activo: Vaciado rápido de cisterna/)).toBeVisible();

  await page.getByLabel('Escenario').selectOption('NORMAL');
  await tankSelect.selectOption('');
  await page.getByRole('button', { name: 'Aplicar escenario' }).click();
  await logout(page);

  await login(page, operator.email, operator.password);
  await expect(page.getByRole('heading', { name: 'Panel operativo' })).toBeVisible();
  await expect(page.getByRole('cell', { name: 'ST-T01' })).toBeVisible();
  await checkWcag(page, '/operator light');

  await page.emulateMedia({ reducedMotion: 'reduce' });
  await page.getByRole('button', { name: 'Activar modo oscuro' }).click();
  await expect(page.locator('.app-root')).toHaveAttribute('data-theme', 'dark');
  await checkWcag(page, '/operator dark');
  await page.getByRole('button', { name: 'Activar modo claro' }).click();

  const crewSelect = page.getByLabel('Cuadrilla para asignación');
  await expect(crewSelect.locator('option')).not.toHaveCount(1);
  const crewValue = await crewSelect.locator('option').nth(1).getAttribute('value');
  await crewSelect.selectOption(crewValue!);

  const complaintRow = page.locator('.item-row', { hasText: uniqueDescription }).first();
  await expect(complaintRow).toBeVisible();
  await complaintRow.getByRole('button', { name: 'En revisión' }).click();
  await expect(complaintRow.getByText(/En revisión/)).toBeVisible();
  await complaintRow.getByRole('button', { name: 'Asignar a cuadrilla' }).click();
  await expect(complaintRow.getByText(/Asignado/)).toBeVisible();
  await logout(page);

  await login(page, crew.email, crew.password);
  await expect(page.getByRole('heading', { name: 'Asignaciones de cuadrilla' })).toBeVisible();
  await checkWcag(page, '/crew');
  const assignedCard = page.locator('.crew-assignment-row', { hasText: uniqueDescription }).first();
  await expect(assignedCard).toBeVisible();
  await expect(assignedCard).toContainText('Av. 7 de Marzo');
  await assignedCard.getByRole('button', { name: 'Iniciar trabajo' }).click();
  await assignedCard.getByLabel('Nota de intervención (opcional)').fill('Válvula regulada en sitio E2E');
  await assignedCard.getByRole('button', { name: 'Marcar resuelto' }).click();
  await expect(assignedCard).toContainText('Válvula regulada en sitio E2E');
  await logout(page);

  await login(page, operator.email, operator.password);
  await expect(page.getByRole('heading', { name: 'Panel operativo' })).toBeVisible();
  const resolvedRow = page.locator('.item-row', { hasText: uniqueDescription }).first();
  await expect(resolvedRow.getByText(/Resuelto/)).toBeVisible();
  await resolvedRow.getByRole('button', { name: 'Cerrar' }).click();
  await expect(resolvedRow.getByText(/Cerrado/)).toBeVisible();

  await page.setViewportSize({ width: 390, height: 844 });
  const overflow = await page.evaluate(
    () => document.documentElement.scrollWidth > document.documentElement.clientWidth + 1
  );
  expect(overflow).toBeFalsy();
});

import AxeBuilder from '@axe-core/playwright';
import { expect, test } from '@playwright/test';

test('public portal loads with public tanks, zero private telemetry leakage, hover/click coverage, and WCAG 2.2 compliance', async ({
  page,
  request
}) => {
  const consoleErrors: string[] = [];
  page.on('console', (msg) => {
    if (msg.type() === 'error') {
      consoleErrors.push(msg.text());
    }
  });

  for (const endpoint of [
    '/api/v1/public/overview',
    '/api/v1/public/zones',
    '/api/v1/public/alerts',
    '/api/v1/public/scheduled-cuts',
    '/api/v1/public/metrics/flow?range=24h'
  ]) {
    const res = await request.get(endpoint);
    expect(res.ok(), endpoint).toBeTruthy();
    const text = await res.text();
    expect(text, endpoint).not.toMatch(/etaMinutes|levelPct|levelMeters|volumeM3/);
  }

  const apiHeadersRes = await request.get('/api/v1/public/overview', {
    headers: { 'X-Correlation-Id': 'invalid value with spaces!' }
  });
  expect(apiHeadersRes.headers()['strict-transport-security']).toContain('max-age=31536000');
  expect(apiHeadersRes.headers()['x-content-type-options']).toBe('nosniff');
  expect(apiHeadersRes.headers()['x-frame-options']).toBe('DENY');
  expect(apiHeadersRes.headers()['referrer-policy']).toBe('strict-origin-when-cross-origin');
  expect(apiHeadersRes.headers()['permissions-policy']).toContain('geolocation=()');
  expect(apiHeadersRes.headers()['content-security-policy']).toContain("default-src 'none'");
  expect(apiHeadersRes.headers()['x-correlation-id']).toMatch(
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/
  );

  const pageResponse = await page.goto('/');
  expect(pageResponse?.headers()['strict-transport-security']).toContain('max-age=31536000');
  expect(pageResponse?.headers()['x-content-type-options']).toBe('nosniff');
  expect(pageResponse?.headers()['x-frame-options']).toBe('DENY');
  expect(pageResponse?.headers()['content-security-policy']).toContain("script-src 'self'");
  await expect(page.getByRole('heading', { name: 'Estado del servicio' })).toBeVisible();
  await expect(page.getByText(/Entorno de demostración independiente/i)).toBeVisible();
  await expect(page.getByRole('main').getByRole('link', { name: 'Hacer un reclamo' })).toBeVisible();
  const overviewRes = await request.get('/api/v1/public/overview');
  expect(overviewRes.ok()).toBeTruthy();
  const overviewJson = await overviewRes.json();
  expect(Array.isArray(overviewJson.tanks)).toBeTruthy();
  expect(overviewJson.tanks.length).toBeGreaterThanOrEqual(5);

  await expect(page.getByRole('region', { name: 'Mapa de cisternas y sectores' })).toBeVisible();
  await expect(page.getByText('Acueducto Desvío Arijón')).toBeVisible();
  await expect(page.locator('.tank-marker')).toHaveCount(overviewJson.tanks.length);
  await expect(page.locator('.aqueduct-crossing-dot')).toHaveCount(0);
  await expect(page.locator('.street-pill-label')).toHaveCount(0);
  const firstMarker = page.locator('.leaflet-marker-icon').first();
  await expect(firstMarker).toBeVisible();
  await firstMarker.click({ force: true });
  await expect(page.locator('.leaflet-overlay-pane path').first()).toBeVisible();
  await page.locator('.leaflet-container').click({ position: { x: 640, y: 120 } });
  await expect(page.locator('.leaflet-overlay-pane path')).toHaveCount(overviewJson.zones.length);
  await expect(page.getByText(/En vivo/i)).toHaveCount(0);
  await expect(page.getByText(/Actualizado:/)).toHaveCount(0);
  await expect(page.getByText(/Municipalidad de Santo Tomé/i)).toHaveCount(0);

  await page.goto('/cuts');
  await expect(page.getByRole('heading', { name: 'Cortes y alertas' })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Alertas activas' })).toBeVisible();

  await page.goto('/flows');
  await expect(page.getByRole('heading', { name: 'Caudales' })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Caudal por tanque y cisterna' })).toBeVisible();
  await page.getByRole('tab', { name: '7 días' }).click();
  await expect(page.getByRole('tab', { name: '7 días' })).toHaveAttribute('aria-selected', 'true');
  await page.getByRole('tab', { name: '30 días' }).click();
  await expect(page.getByRole('tab', { name: '30 días' })).toHaveAttribute('aria-selected', 'true');
  await page.getByRole('tab', { name: '24 horas' }).click();

  await page.goto('/privacy');
  await expect(page.getByRole('heading', { name: 'Política de privacidad' })).toBeVisible();
  await expect(page.getByText(/HttpOnly|SameSite|CSRF/i)).toHaveCount(0);

  await page.goto('/transparency');
  await expect(page.getByRole('heading', { name: 'Transparencia y alcance de datos' })).toBeVisible();
  await expect(page.getByText(/GET \/api\//i)).toHaveCount(0);

  await page.goto('/');
  await page.waitForTimeout(450);

  const axeResults = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21aa', 'wcag22aa'])
    .exclude('.leaflet-container')
    .analyze();
  const severe = axeResults.violations.filter(
    (v) => v.impact === 'critical' || v.impact === 'serious'
  );
  expect(severe, JSON.stringify(severe, null, 2)).toEqual([]);

  await page.setViewportSize({ width: 390, height: 844 });
  const hasHorizontalOverflow = await page.evaluate(
    () => document.documentElement.scrollWidth > document.documentElement.clientWidth + 1
  );
  expect(hasHorizontalOverflow).toBeFalsy();
  expect(consoleErrors.filter((e) => !e.includes('tile.openstreetmap.org'))).toEqual([]);
});

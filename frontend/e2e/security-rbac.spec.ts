import { expect, test } from '@playwright/test';
import { getDemoAccount } from './demoAccounts';

test('enforces auth, CSRF double-submit, RBAC, and zero browser token storage', async ({
  page,
  request
}) => {
  for (const path of [
    '/api/v1/auth/me',
    '/api/v1/citizen/complaints',
    '/api/v1/operator/dashboard',
    '/api/v1/operator/alerts',
    '/api/v1/operator/crews',
    '/api/v1/crew/assignments',
    '/api/v1/admin/users',
    '/api/v1/admin/simulator/scenarios'
  ]) {
    const res = await request.get(path);
    expect(res.status(), path).toBe(401);
  }

  const internalRes = await request.get('/internal/v1/tanks', {
    headers: { 'X-Internal-Service-Token': 'spoofed-external-token' }
  });
  expect(internalRes.status()).toBe(404);

  const refreshNoCsrf = await request.post('/api/v1/auth/refresh');
  expect(refreshNoCsrf.status()).toBe(403);

  const complaintNoCsrf = await request.post('/api/v1/citizen/complaints', {
    data: { categoryId: '00000000-0000-0000-0000-000000000001', description: 'Intento sin CSRF' }
  });
  expect(complaintNoCsrf.status()).toBe(403);

  await page.goto('/crew');
  await expect(page.getByRole('heading', { name: 'Acceso restringido' })).toBeVisible();
  await expect(page.getByText(/cuentas de cuadrilla/i)).toBeVisible();
  await page.goto('/operator');
  await expect(page.getByRole('heading', { name: 'Acceso restringido' })).toBeVisible();
  await expect(page.getByText(/cuentas de operación/i)).toBeVisible();
  await page.goto('/admin');
  await expect(page.getByRole('heading', { name: 'Acceso restringido' })).toBeVisible();
  await expect(page.getByText(/cuentas de administración/i)).toBeVisible();

  const citizen = getDemoAccount('citizen');
  await page.goto('/login');
  await page.getByLabel('Correo electrónico o DNI').fill(citizen.email);
  await page.getByLabel('Contraseña', { exact: true }).fill('wrong-password-123');
  await page.getByRole('button', { name: 'Iniciar sesión' }).click();
  await expect(page.getByRole('alert')).toBeVisible();

  await page.getByLabel('Contraseña', { exact: true }).fill(citizen.password);
  await page.getByRole('button', { name: 'Iniciar sesión' }).click();
  await expect(page.getByRole('heading', { name: 'Nuevo reclamo' })).toBeVisible();

  const storedTokens = await page.evaluate(() => ({
    local: Object.keys(window.localStorage),
    session: Object.keys(window.sessionStorage)
  }));
  expect(storedTokens.local).toEqual([]);
  expect(storedTokens.session).toEqual([]);

  for (const forbiddenPath of [
    '/api/v1/operator/dashboard',
    '/api/v1/operator/complaints',
    '/api/v1/operator/crews',
    '/api/v1/crew/assignments',
    '/api/v1/admin/users',
    '/api/v1/admin/simulator/scenarios'
  ]) {
    const res = await page.request.get(forbiddenPath);
    expect(res.status(), forbiddenPath).toBe(403);
  }
});

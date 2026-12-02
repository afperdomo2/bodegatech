import { expect, test } from '@playwright/test';

test.describe('navegación como ADMIN', () => {
  test('el sidebar muestra administración y parametrización', async ({ page }) => {
    await page.goto('/dashboard');

    await expect(page.getByRole('link', { name: 'Administración' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Productos' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Inventario' })).toBeVisible();
  });

  test('recargar la página conserva la sesión', async ({ page }) => {
    await page.goto('/inventory');
    await expect(page.getByRole('heading', { name: 'Inventario' })).toBeVisible();

    await page.reload();

    await expect(page).toHaveURL(/\/inventory$/);
    await expect(page.getByRole('heading', { name: 'Inventario' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Menú de usuario' })).toBeVisible();
  });
});

test.describe('navegación como OPERADOR', () => {
  test.use({ storageState: 'e2e/.auth/operator.json' });

  test('no ve administración y /admin redirige al dashboard', async ({ page }) => {
    await page.goto('/dashboard');

    await expect(page.getByRole('button', { name: 'Menú de usuario' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Administración' })).toHaveCount(0);
    await expect(page.getByRole('link', { name: 'Reportes' })).toHaveCount(0);
    await expect(page.getByRole('link', { name: 'Registrar Movimiento' })).toBeVisible();

    await page.goto('/admin');
    await expect(page).toHaveURL(/\/dashboard$/);

    await page.goto('/reports');
    await expect(page).toHaveURL(/\/dashboard$/);
  });
});

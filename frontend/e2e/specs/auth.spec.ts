import { expect, test } from '@playwright/test';
import { ADMIN } from '../helpers/api';

const anonymous = { cookies: [], origins: [] };

test.describe('inicio de sesión', () => {
  test.use({ storageState: anonymous });

  test('credenciales válidas llevan al dashboard', async ({ page }) => {
    await page.goto('/login');

    await page.locator('#login-email').fill(ADMIN.email);
    await page.locator('#login-password').fill(ADMIN.password);
    await page.getByRole('button', { name: 'Acceder' }).click();

    await expect(page).toHaveURL(/\/dashboard$/);
    await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Menú de usuario' })).toBeVisible();
  });

  test('credenciales inválidas muestran el error del backend', async ({ page }) => {
    await page.goto('/login');

    await page.locator('#login-email').fill(ADMIN.email);
    await page.locator('#login-password').fill('clave-incorrecta');
    await page.getByRole('button', { name: 'Acceder' }).click();

    await expect(page.getByRole('alert')).toContainText('Email o contraseña incorrectos.');
    await expect(page).toHaveURL(/\/login$/);
  });

  test('sin sesión redirige a login conservando returnUrl', async ({ page }) => {
    await page.goto('/inventory');

    await expect(page.getByRole('heading', { name: 'Iniciar sesión' })).toBeVisible();
    await expect(page).toHaveURL((url) => url.pathname === '/login');
    await expect(page).toHaveURL((url) => url.searchParams.get('returnUrl') === '/inventory');
  });
});

test.describe('cierre de sesión', () => {
  test.use({ storageState: anonymous });

  test('el menú de usuario cierra la sesión', async ({ page }) => {
    // Sesión propia: el logout invalida la sesión en el servidor y no debe
    // arrastrar al storageState compartido del resto de la suite.
    await page.goto('/login');
    await page.locator('#login-email').fill(ADMIN.email);
    await page.locator('#login-password').fill(ADMIN.password);
    await page.getByRole('button', { name: 'Acceder' }).click();
    await expect(page).toHaveURL(/\/dashboard$/);

    await page.getByRole('button', { name: 'Menú de usuario' }).click();
    await page.getByRole('menuitem', { name: 'Cerrar sesión' }).click();

    await expect(page).toHaveURL((url) => url.pathname === '/login');
    await expect(page).toHaveURL((url) => url.searchParams.get('reason') === 'logout');
    await expect(page.getByText('Sesión cerrada correctamente.')).toBeVisible();
  });
});

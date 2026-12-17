import { expect, test } from '@playwright/test';

test('muestra los KPIs, el gráfico y la actividad reciente', async ({ page }) => {
  await page.goto('/dashboard');

  await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Valor Total de Inventario' })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Alertas de Stock Bajo' })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Bodegas Activas' })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Movimientos Hoy' })).toBeVisible();

  await expect(
    page.getByRole('img', { name: /Unidades de entrada y salida por día/ }),
  ).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Actividad Reciente' })).toBeVisible();
  await expect(page.getByRole('alert')).toHaveCount(0);
});

test('el botón Actualizar vuelve a pedir el resumen', async ({ page }) => {
  await page.goto('/dashboard');
  await expect(page.getByRole('heading', { name: 'Valor Total de Inventario' })).toBeVisible();

  const response = page.waitForResponse(
    (res) => res.url().includes('/api/dashboard/summary') && res.status() === 200,
  );
  await page.getByRole('button', { name: 'Actualizar resumen' }).click();

  await response;
  await expect(page.getByRole('heading', { name: 'Valor Total de Inventario' })).toBeVisible();
});

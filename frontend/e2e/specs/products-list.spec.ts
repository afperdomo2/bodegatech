import { expect, test } from '@playwright/test';

const ROW = 'data-table-row';

test.describe('listado de productos', () => {
  test('muestra la primera página y el pie de paginación', async ({ page }) => {
    await page.goto('/parametrization/products');

    await expect(page.getByRole('heading', { name: 'Productos' })).toBeVisible();
    await expect(page.getByTestId(ROW)).toHaveCount(10);
    await expect(page.getByText(/Mostrando\s+1\s+a\s+10\s+de\s+\d+\s+resultados/)).toBeVisible();
  });

  test('la búsqueda filtra y queda reflejada en la URL', async ({ page }) => {
    await page.goto('/parametrization/products');

    await page.getByLabel('Buscar productos').fill('Agua');

    await expect(page).toHaveURL((url) => url.searchParams.get('q') === 'Agua');
    await expect(page.getByTestId(ROW)).toHaveCount(1);
    await expect(page.getByTestId(ROW).first()).toContainText('Agua Mineral 600 ml');
    await expect(page.getByTestId(ROW).first()).toContainText('SKU: AGU-BEB-0001');
  });

  test('el orden por menú y por cabecera actualiza la URL', async ({ page }) => {
    await page.goto('/parametrization/products');

    await page.getByRole('button', { name: /Ordenar por/ }).click();
    await page.getByRole('menuitemradio', { name: 'Nombre (A-Z)' }).click();

    await expect(page).toHaveURL((url) => url.searchParams.get('sort') === 'name');
    await expect(page).toHaveURL((url) => url.searchParams.get('dir') === 'asc');

    await page.getByRole('button', { name: /Precio de Venta/ }).click();

    await expect(page).toHaveURL((url) => url.searchParams.get('sort') === 'salePrice');
    await expect(page).toHaveURL((url) => url.searchParams.get('dir') === 'desc');
  });

  test('la paginación sobrevive a una recarga', async ({ page }) => {
    await page.goto('/parametrization/products');
    await expect(page.getByTestId(ROW)).toHaveCount(10);

    await page.getByRole('button', { name: /Siguiente/ }).click();
    await expect(page).toHaveURL((url) => url.searchParams.get('page') === '2');

    await page.reload();

    await expect(page).toHaveURL((url) => url.searchParams.get('page') === '2');
    await expect(page.getByText(/Mostrando\s+11\s+a\s+\d+\s+de\s+\d+\s+resultados/)).toBeVisible();
    await expect(page.getByTestId(ROW).first()).toBeVisible();
  });
});

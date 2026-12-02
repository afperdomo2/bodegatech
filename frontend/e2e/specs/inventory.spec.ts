import { expect, test } from '@playwright/test';
import { SEED } from '../helpers/api';

const ROW = 'data-table-row';

test.describe('inventario', () => {
  test('filtra por bodega y conserva el filtro en la URL', async ({ page }) => {
    await page.goto('/inventory');

    await page
      .getByLabel('Filtrar por bodega')
      .selectOption({ label: `${SEED.warehouseName} (${SEED.warehouseCode})` });

    await expect(page).toHaveURL((url) => url.searchParams.get('warehouse') === SEED.warehouseId);
    await expect(page.getByText(`Bodega: ${SEED.warehouseName}`)).toBeVisible();
    await expect(page.getByTestId(ROW).first()).toContainText(SEED.warehouseCode);
    await expect(page.getByTestId(ROW).first()).toContainText(SEED.warehouseName);
  });

  test('el filtro de stock bajo abre el detalle de una fila', async ({ page }) => {
    await page.goto('/inventory');

    await page.getByRole('button', { name: /Stock bajo/ }).click();

    await expect(page).toHaveURL((url) => url.searchParams.get('lowStock') === 'true');
    await expect(page.getByText('Stock bajo', { exact: true }).first()).toBeVisible();

    const firstRow = page.getByTestId(ROW).first();
    await expect(firstRow).toBeVisible();
    await firstRow.getByRole('button', { name: 'Ver detalle' }).click();

    const dialog = page.getByRole('dialog');
    await expect(dialog).toHaveAccessibleName('Detalle de Inventario');
    await expect(dialog.getByText('Código', { exact: true })).toBeVisible();
    await expect(dialog.getByText(/^SKU: /)).toBeVisible();
  });
});

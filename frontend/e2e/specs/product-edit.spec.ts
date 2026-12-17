import { expect, test } from '@playwright/test';
import { createProduct, deleteProduct, renameProduct } from '../helpers/api';

const ROW = 'data-table-row';

test.describe('edición de producto', () => {
  test('el modal carga el detalle fresco, no el de la fila', async ({ page }, testInfo) => {
    const product = await createProduct(page, `fresco-${testInfo.workerIndex}-${Date.now()}`);
    try {
      await page.goto('/parametrization/products');
      const row = page.getByTestId(ROW).filter({ hasText: product.name });
      await expect(row).toBeVisible();

      const updatedName = `${product.name} actualizado`;
      await renameProduct(page, product.id, updatedName);

      await row.getByRole('button', { name: 'Editar' }).click();

      const dialog = page.getByRole('dialog');
      await expect(dialog).toHaveAccessibleName(`Editar: ${updatedName}`);
      await expect(dialog.getByTestId('product-form-name')).toHaveValue(updatedName);

      const sku = dialog.getByTestId('product-form-sku');
      await expect(sku).not.toHaveValue('');
      await expect(sku).not.toBeEditable();

      await dialog.getByRole('button', { name: 'Cancelar' }).click();
      await expect(dialog).toBeHidden();
    } finally {
      await deleteProduct(page, product.id);
    }
  });

  test('guardar el nombre persiste y muestra el toast', async ({ page }, testInfo) => {
    const product = await createProduct(page, `editar-${testInfo.workerIndex}-${Date.now()}`);
    try {
      await page.goto('/parametrization/products');
      const row = page.getByTestId(ROW).filter({ hasText: product.name });
      await expect(row).toBeVisible();

      await row.getByRole('button', { name: 'Editar' }).click();

      const dialog = page.getByRole('dialog');
      await expect(dialog).toHaveAccessibleName(`Editar: ${product.name}`);

      const newName = `${product.name} editado`;
      const nameInput = dialog.getByTestId('product-form-name');
      await expect(nameInput).toHaveValue(product.name);
      await nameInput.fill(newName);

      await dialog.getByRole('button', { name: 'Confirmar' }).click();

      await expect(
        page.getByRole('alert').filter({ hasText: 'Producto actualizado correctamente' }),
      ).toBeVisible();
      await expect(page.getByTestId(ROW).filter({ hasText: newName })).toBeVisible();
    } finally {
      await deleteProduct(page, product.id);
    }
  });
});

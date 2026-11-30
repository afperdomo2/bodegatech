import { InventoryComponent } from './inventory/pages/inventory/inventory';
import { INVENTORY_ROUTES } from './inventory.routes';

describe('INVENTORY_ROUTES', () => {
  it('monta el inventario en la ruta raíz y declara movimientos', () => {
    expect(INVENTORY_ROUTES.map((route) => route.path)).toEqual([
      '',
      'movements',
      'movements-register',
    ]);
  });

  it('el inventario usa componente directo y movimientos carga perezoso', () => {
    expect(INVENTORY_ROUTES[0].component).toBe(InventoryComponent);
    expect(typeof INVENTORY_ROUTES[1].loadComponent).toBe('function');
    expect(typeof INVENTORY_ROUTES[2].loadChildren).toBe('function');
  });

  it('los cargadores perezosos resuelven a un componente y a un arreglo de rutas', async () => {
    const component = await INVENTORY_ROUTES[1].loadComponent?.();
    const children = (await INVENTORY_ROUTES[2].loadChildren?.()) as unknown[];

    expect(component).toBeDefined();
    expect(Array.isArray(children)).toBe(true);
  });
});

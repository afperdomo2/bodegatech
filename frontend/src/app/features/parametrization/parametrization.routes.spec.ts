import { CategoriesComponent } from './categories/pages/categories/categories';
import { ProductsComponent } from './products/pages/products/products';
import { SuppliersComponent } from './suppliers/pages/suppliers/suppliers';
import { UnitsComponent } from './units/pages/units/units';
import { WarehousesComponent } from './warehouses/pages/warehouses/warehouses';
import { PARAMETRIZATION_ROUTES } from './parametrization.routes';

describe('PARAMETRIZATION_ROUTES', () => {
  it('declara las cinco secciones de parametrización', () => {
    expect(PARAMETRIZATION_ROUTES.map((route) => route.path)).toEqual([
      'categories',
      'units',
      'products',
      'suppliers',
      'warehouses',
    ]);
  });

  it('cada sección monta su página', () => {
    expect(PARAMETRIZATION_ROUTES.map((route) => route.component)).toEqual([
      CategoriesComponent,
      UnitsComponent,
      ProductsComponent,
      SuppliersComponent,
      WarehousesComponent,
    ]);
  });
});

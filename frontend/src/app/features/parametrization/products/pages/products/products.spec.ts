import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, Router } from '@angular/router';
import type { Params } from '@angular/router';
import { vi } from 'vitest';
import type {
  ProductDetail,
  ProductStatsDto,
  ProductSummaryDto,
} from '../../../../../core/models/responses/product.responses';
import type { CategorySummaryDto } from '../../../../../core/models/responses/category.responses';
import type { MeasurementUnitSummaryDto } from '../../../../../core/models/responses/unit.responses';
import type { SupplierSummaryDto } from '../../../../../core/models/responses/supplier.responses';
import { ModalService } from '../../../../../shared/services/modal.service';
import { ToastService } from '../../../../../shared/services/toast.service';
import { AuthService } from '../../../../../core/auth/auth.service';
import { mockRouterQuery, type RouterQueryStub } from '../../../../../../testing/mocks';
import { product, productDetail, productStats } from '../../../../../../testing/fixtures';
import { ProductStateService } from '../../state/product-state.service';
import { ProductsComponent } from './products';

function createStateMock() {
  const products = signal<ProductSummaryDto[]>([product()]);
  const isLoading = signal(false);
  const isSaving = signal(false);
  const isDeleting = signal(false);
  const isLoadingDetail = signal(false);
  const selectedDetail = signal<ProductDetail | null>(null);
  const generalError = signal<string | null>(null);
  const fieldErrors = signal<Record<string, string>>({});
  const stats = signal<ProductStatsDto | null>(productStats());
  const operationSuccess = signal(0);
  const categories = signal<CategorySummaryDto[]>([]);
  const units = signal<MeasurementUnitSummaryDto[]>([]);
  const suppliers = signal<SupplierSummaryDto[]>([]);
  const isLoadingFormDeps = signal(false);
  const pageSize = signal(10);
  const totalElements = signal(1);

  return {
    products,
    isLoading,
    isSaving,
    isDeleting,
    isLoadingDetail,
    selectedDetail,
    generalError,
    fieldErrors,
    stats,
    operationSuccess,
    categories,
    units,
    suppliers,
    isLoadingFormDeps,
    pageSize,
    totalElements,
    isEmpty: computed(() => products().length === 0 && !isLoading()),
    loadProducts: vi.fn(),
    loadStats: vi.fn(),
    loadFormDependencies: vi.fn(),
    loadProductById: vi.fn(),
    createProduct: vi.fn(),
    updateProduct: vi.fn(),
    deleteProduct: vi.fn(),
    clearErrors: vi.fn(),
  };
}

type StateMock = ReturnType<typeof createStateMock>;

describe('ProductsComponent', () => {
  let state: StateMock;
  let routerStub: RouterQueryStub;

  async function setup(
    params: Params = {},
    permissions: { write?: boolean; delete?: boolean } = {},
  ) {
    routerStub = mockRouterQuery(params);
    state = createStateMock();

    await TestBed.configureTestingModule({
      imports: [ProductsComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ProductStateService, useValue: state },
        { provide: Router, useValue: routerStub.router },
        { provide: ActivatedRoute, useValue: routerStub.route },
        {
          provide: AuthService,
          useValue: {
            can: (permission: string) =>
              (permission === 'products:write' && permissions.write) ||
              (permission === 'products:delete' && permissions.delete),
          },
        },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(ProductsComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    return fixture;
  }

  function lastNavigationParams(): Record<string, unknown> {
    const calls = vi.mocked(routerStub.router.navigate).mock.calls;
    return (calls.at(-1)?.[1] as { queryParams: Record<string, unknown> }).queryParams;
  }

  it('carga el listado con los valores de la URL al iniciar', async () => {
    await setup({ page: '2', size: '25', status: 'active', sort: 'name', dir: 'asc' });

    expect(state.loadProducts).toHaveBeenCalledWith(2, 10, true, 'name', 'asc', '');
  });

  it('usa los valores por defecto cuando la URL no trae parámetros', async () => {
    await setup();

    expect(state.loadProducts).toHaveBeenCalledWith(1, 10, null, 'createdAt', 'desc', '');
  });

  it('normaliza valores inválidos de la URL', async () => {
    await setup({ page: '0', status: 'otro', sort: 'desconocido', dir: 'raro' });

    expect(state.loadProducts).toHaveBeenCalledWith(1, 10, null, 'createdAt', 'desc', '');
  });

  it('recarga el listado cuando cambian los query params', async () => {
    const fixture = await setup();
    state.loadProducts.mockClear();

    routerStub.setParams({ page: '3', status: 'inactive' });
    fixture.detectChanges();
    await fixture.whenStable();

    expect(state.loadProducts).toHaveBeenCalledWith(3, 10, false, 'createdAt', 'desc', '');
  });

  it('carga el listado con la búsqueda de la URL', async () => {
    await setup({ q: 'laptop' });

    expect(state.loadProducts).toHaveBeenCalledWith(1, 10, null, 'createdAt', 'desc', 'laptop');
  });

  it('guarda la búsqueda en la URL y reinicia la página', async () => {
    const fixture = await setup({ page: '3' });

    fixture.componentInstance.onSearch('  laptop  ');

    expect(lastNavigationParams()).toEqual({ q: 'laptop', page: null });
  });

  it('carga los conteos de estado al iniciar', async () => {
    await setup();

    expect(state.loadStats).toHaveBeenCalled();
  });

  it('navega a la página elegida con replaceUrl', async () => {
    const fixture = await setup();

    fixture.componentInstance.onPageChange(3);

    expect(routerStub.router.navigate).toHaveBeenCalledWith([], {
      relativeTo: routerStub.route,
      queryParams: { page: 3 },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  });

  it('borra el parámetro page al volver a la primera página', async () => {
    const fixture = await setup();

    fixture.componentInstance.onPageChange(1);

    expect(lastNavigationParams()).toEqual({ page: null });
  });

  it('navega al cambiar el filtro de estado y resetea la página', async () => {
    const fixture = await setup();

    fixture.componentInstance.onIsActiveFilterChange('inactive');
    expect(lastNavigationParams()).toEqual({ status: 'inactive', page: null });

    fixture.componentInstance.onIsActiveFilterChange('all');
    expect(lastNavigationParams()).toEqual({ status: null, page: null });
  });

  it('navega al cambiar el orden y resetea la página', async () => {
    const fixture = await setup();

    fixture.componentInstance.onSortChange('salePrice:desc');
    expect(lastNavigationParams()).toEqual({ sort: 'salePrice', dir: 'desc', page: null });

    fixture.componentInstance.onSortChange('createdAt:asc');
    expect(lastNavigationParams()).toEqual({ sort: null, dir: 'asc', page: null });
  });

  it('ordena desde el header y limpia el orden al desactivarlo', async () => {
    const fixture = await setup();

    fixture.componentInstance.onHeaderSort({ field: 'name', direction: 'asc' });
    expect(lastNavigationParams()).toEqual({ sort: 'name', dir: 'asc', page: null });

    fixture.componentInstance.onHeaderSort({ field: 'name', direction: null });
    expect(lastNavigationParams()).toEqual({ sort: null, dir: null, page: null });
  });

  it('abre la edición cargando el detalle por id (regresión trampa 4)', async () => {
    const fixture = await setup();

    fixture.componentInstance.onEditClick(product({ id: 'prod-9' }));

    expect(state.loadFormDependencies).toHaveBeenCalled();
    expect(state.loadProductById).toHaveBeenCalledWith('prod-9');
    expect(fixture.componentInstance.selectedProduct()?.id).toBe('prod-9');
  });

  it('abre el modal de edición cuando llega el detalle', async () => {
    const fixture = await setup();
    const modal = TestBed.inject(ModalService);

    fixture.componentInstance.onEditClick(product({ id: 'prod-9' }));
    state.selectedDetail.set(productDetail({ id: 'prod-9', name: 'Monitor 27"' }));
    fixture.detectChanges();
    await fixture.whenStable();

    expect(modal.isOpen()).toBe(true);
    expect(modal.title()).toBe('Editar: Monitor 27"');
  });

  it('muestra el estado vacío según el filtro activo', async () => {
    const fixture = await setup({ status: 'active' });
    state.products.set([]);

    fixture.detectChanges();
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('No hay productos activos');
  });

  it('muestra el estado vacío por defecto sin registros', async () => {
    const fixture = await setup();
    state.products.set([]);

    fixture.detectChanges();
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('No hay productos registrados');
  });

  it('notifica el error general con un toast', async () => {
    const fixture = await setup();
    const toast = TestBed.inject(ToastService);
    const errorSpy = vi.spyOn(toast, 'error');

    state.generalError.set('No se pudo cargar el listado');
    fixture.detectChanges();
    await fixture.whenStable();

    expect(errorSpy).toHaveBeenCalledWith('No se pudo cargar el listado');
  });

  it('oculta las acciones de escritura a un rol de solo lectura', async () => {
    const fixture = await setup();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.textContent).not.toContain('Nuevo Producto');
    expect(element.querySelector('button[aria-label="Editar"]')).toBeNull();
    expect(element.querySelector('button[aria-label="Eliminar"]')).toBeNull();
  });

  it('muestra las acciones a un rol con permisos', async () => {
    const fixture = await setup({}, { write: true, delete: true });
    const element = fixture.nativeElement as HTMLElement;

    expect(element.textContent).toContain('Nuevo Producto');
    expect(element.querySelector('button[aria-label="Editar"]')).not.toBeNull();
    expect(element.querySelector('button[aria-label="Eliminar"]')).not.toBeNull();
  });
});

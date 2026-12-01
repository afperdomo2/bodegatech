import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import type { Params } from '@angular/router';
import { vi } from 'vitest';
import type {
  WarehouseDetail,
  WarehouseDto,
} from '../../../../../core/models/responses/warehouse.responses';
import type { StatusStatsDto } from '../../../../../core/models/api.models';
import { ModalService } from '../../../../../shared/services/modal.service';
import { ToastService } from '../../../../../shared/services/toast.service';
import { mockRouterQuery, type RouterQueryStub } from '../../../../../../testing/mocks';
import { statusStats, warehouse } from '../../../../../../testing/fixtures';
import { WarehouseStateService } from '../../state/warehouse-state.service';
import { WarehousesComponent } from './warehouses';

function createStateMock() {
  const warehouses = signal<WarehouseDto[]>([warehouse()]);
  const isLoading = signal(false);
  const isSaving = signal(false);
  const isDeleting = signal(false);
  const isLoadingDetail = signal(false);
  const selectedDetail = signal<WarehouseDetail | null>(null);
  const generalError = signal<string | null>(null);
  const fieldErrors = signal<Record<string, string>>({});
  const stats = signal<StatusStatsDto | null>(statusStats());
  const operationSuccess = signal(0);
  const pageSize = signal(10);
  const totalElements = signal(1);

  return {
    warehouses,
    isLoading,
    isSaving,
    isDeleting,
    isLoadingDetail,
    selectedDetail,
    generalError,
    fieldErrors,
    stats,
    operationSuccess,
    pageSize,
    totalElements,
    isEmpty: computed(() => warehouses().length === 0 && !isLoading()),
    loadWarehouses: vi.fn(),
    loadStats: vi.fn(),
    loadWarehouseById: vi.fn(),
    createWarehouse: vi.fn(),
    updateWarehouse: vi.fn(),
    deleteWarehouse: vi.fn(),
    clearErrors: vi.fn(),
  };
}

type StateMock = ReturnType<typeof createStateMock>;

describe('WarehousesComponent', () => {
  let state: StateMock;
  let routerStub: RouterQueryStub;

  async function setup(params: Params = {}) {
    routerStub = mockRouterQuery(params);
    state = createStateMock();

    await TestBed.configureTestingModule({
      imports: [WarehousesComponent],
      providers: [
        { provide: WarehouseStateService, useValue: state },
        { provide: Router, useValue: routerStub.router },
        { provide: ActivatedRoute, useValue: routerStub.route },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(WarehousesComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    return fixture;
  }

  function lastNavigationParams(): Record<string, unknown> {
    const calls = vi.mocked(routerStub.router.navigate).mock.calls;
    return (calls.at(-1)?.[1] as { queryParams: Record<string, unknown> }).queryParams;
  }

  it('carga el listado con los valores de la URL al iniciar', async () => {
    await setup({ page: '2', status: 'inactive', sort: 'code', dir: 'asc' });

    expect(state.loadWarehouses).toHaveBeenCalledWith(2, 10, false, 'code', 'asc');
  });

  it('usa los valores por defecto cuando la URL no trae parámetros', async () => {
    await setup();

    expect(state.loadWarehouses).toHaveBeenCalledWith(1, 10, null, 'createdAt', 'desc');
  });

  it('carga los conteos de estado al iniciar', async () => {
    await setup();

    expect(state.loadStats).toHaveBeenCalled();
  });

  it('navega a la página elegida con replaceUrl', async () => {
    const fixture = await setup();

    fixture.componentInstance.onPageChange(2);

    expect(routerStub.router.navigate).toHaveBeenCalledWith([], {
      relativeTo: routerStub.route,
      queryParams: { page: 2 },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  });

  it('navega al cambiar el filtro de estado y resetea la página', async () => {
    const fixture = await setup();

    fixture.componentInstance.onIsActiveFilterChange('active');
    expect(lastNavigationParams()).toEqual({ status: 'active', page: null });
  });

  it('navega al cambiar el orden y limpia el orden desde el header', async () => {
    const fixture = await setup();

    fixture.componentInstance.onSortChange('code:desc');
    expect(lastNavigationParams()).toEqual({ sort: 'code', dir: 'desc', page: null });

    fixture.componentInstance.onHeaderSort({ field: 'name', direction: null });
    expect(lastNavigationParams()).toEqual({ sort: null, dir: null, page: null });
  });

  it('abre la edición cargando el detalle por id (regresión trampa 4)', async () => {
    const fixture = await setup();
    const modal = TestBed.inject(ModalService);

    fixture.componentInstance.onEditClick(warehouse({ id: 'wh-9' }));
    expect(state.loadWarehouseById).toHaveBeenCalledWith('wh-9');
    expect(fixture.componentInstance.selectedWarehouse()?.id).toBe('wh-9');

    state.selectedDetail.set(warehouse({ id: 'wh-9', name: 'Bodega sur' }));
    fixture.detectChanges();
    await fixture.whenStable();

    expect(modal.isOpen()).toBe(true);
    expect(modal.title()).toBe('Editar: Bodega sur');
  });

  it('muestra el estado vacío según el filtro activo', async () => {
    const fixture = await setup({ status: 'active' });
    state.warehouses.set([]);

    fixture.detectChanges();
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('No hay bodegas activas');
  });

  it('notifica el error general con un toast', async () => {
    const fixture = await setup();
    const toast = TestBed.inject(ToastService);
    const errorSpy = vi.spyOn(toast, 'error');

    state.generalError.set('No se pudieron cargar las bodegas');
    fixture.detectChanges();
    await fixture.whenStable();

    expect(errorSpy).toHaveBeenCalledWith('No se pudieron cargar las bodegas');
  });
});

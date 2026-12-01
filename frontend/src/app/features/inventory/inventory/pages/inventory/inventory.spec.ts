import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import type { Params } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import type {
  InventoryDto,
  InventoryStatsDto,
  InventorySummaryDto,
} from '../../../../../core/models/responses/inventory.responses';
import { ModalService } from '../../../../../shared/services/modal.service';
import { ToastService } from '../../../../../shared/services/toast.service';
import { WarehouseService } from '../../../../../core/services/warehouse.service';
import { mockRouterQuery, type RouterQueryStub } from '../../../../../../testing/mocks';
import {
  inventory,
  inventoryStats,
  inventorySummary,
  pagedOk,
  warehouse,
} from '../../../../../../testing/fixtures';
import { InventoryStateService } from '../../state/inventory-state.service';
import { InventoryComponent } from './inventory';

function createStateMock() {
  const items = signal<InventorySummaryDto[]>([inventorySummary()]);
  const isLoading = signal(false);
  const isLoadingDetail = signal(false);
  const selectedDetail = signal<InventoryDto | null>(null);
  const generalError = signal<string | null>(null);
  const stats = signal<InventoryStatsDto | null>(inventoryStats());
  const pageSize = signal(10);
  const totalElements = signal(1);

  return {
    items,
    isLoading,
    isLoadingDetail,
    selectedDetail,
    generalError,
    stats,
    pageSize,
    totalElements,
    isEmpty: computed(() => items().length === 0 && !isLoading()),
    loadInventories: vi.fn(),
    loadStats: vi.fn(),
    loadInventoryById: vi.fn(),
    clearErrors: vi.fn(),
  };
}

type StateMock = ReturnType<typeof createStateMock>;

describe('InventoryComponent', () => {
  let state: StateMock;
  let routerStub: RouterQueryStub;
  let warehouseGetAll: ReturnType<typeof vi.fn>;

  async function setup(params: Params = {}) {
    routerStub = mockRouterQuery(params);
    state = createStateMock();
    warehouseGetAll = vi
      .fn()
      .mockReturnValue(of(pagedOk([warehouse()], { pageSize: 200, totalElements: 1 })));

    await TestBed.configureTestingModule({
      imports: [InventoryComponent],
      providers: [
        { provide: InventoryStateService, useValue: state },
        { provide: WarehouseService, useValue: { getAll: warehouseGetAll } },
        { provide: Router, useValue: routerStub.router },
        { provide: ActivatedRoute, useValue: routerStub.route },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(InventoryComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    return fixture;
  }

  function lastNavigationParams(): Record<string, unknown> {
    const calls = vi.mocked(routerStub.router.navigate).mock.calls;
    return (calls.at(-1)?.[1] as { queryParams: Record<string, unknown> }).queryParams;
  }

  it('carga el listado con los valores de la URL al iniciar', async () => {
    await setup({ page: '2', warehouse: 'wh-1', lowStock: 'true', sort: 'quantity', dir: 'asc' });

    expect(state.loadInventories).toHaveBeenCalledWith(2, 10, 'wh-1', true, 'quantity', 'asc', '');
  });

  it('usa los valores por defecto cuando la URL no trae parámetros', async () => {
    await setup();

    expect(state.loadInventories).toHaveBeenCalledWith(
      1,
      10,
      undefined,
      undefined,
      'createdAt',
      'desc',
      '',
    );
  });

  it('carga el listado con la búsqueda de la URL', async () => {
    await setup({ q: 'laptop' });

    expect(state.loadInventories).toHaveBeenCalledWith(
      1,
      10,
      undefined,
      undefined,
      'createdAt',
      'desc',
      'laptop',
    );
  });

  it('guarda la búsqueda en la URL y reinicia la página', async () => {
    const fixture = await setup({ page: '3' });

    fixture.componentInstance.onSearch('  laptop  ');

    expect(lastNavigationParams()).toEqual({ q: 'laptop', page: null });
  });

  it('carga los conteos respetando la bodega de la URL', async () => {
    await setup({ warehouse: 'wh-1' });

    expect(state.loadStats).toHaveBeenCalledWith('wh-1');
  });

  it('carga la lista de bodegas para el filtro al iniciar', async () => {
    const fixture = await setup();

    expect(warehouseGetAll).toHaveBeenCalledWith(1, 200);
    expect(fixture.componentInstance.warehouses()).toHaveLength(1);
  });

  it('navega al cambiar el filtro de bodega y al limpiarlo', async () => {
    const fixture = await setup();

    fixture.componentInstance.onWarehouseFilterChange('wh-2');
    expect(lastNavigationParams()).toEqual({ warehouse: 'wh-2', page: null });

    fixture.componentInstance.clearWarehouse();
    expect(lastNavigationParams()).toEqual({ warehouse: null, page: null });
  });

  it('navega al cambiar el filtro de stock bajo', async () => {
    const fixture = await setup();

    fixture.componentInstance.onStockFilterChange('low');
    expect(lastNavigationParams()).toEqual({ lowStock: 'true', page: null });

    fixture.componentInstance.onStockFilterChange('all');
    expect(lastNavigationParams()).toEqual({ lowStock: null, page: null });
  });

  it('navega al cambiar de página con replaceUrl', async () => {
    const fixture = await setup();

    fixture.componentInstance.onPageChange(3);

    expect(routerStub.router.navigate).toHaveBeenCalledWith([], {
      relativeTo: routerStub.route,
      queryParams: { page: 3 },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  });

  it('navega al cambiar el orden y limpia todos los filtros', async () => {
    const fixture = await setup();

    fixture.componentInstance.onSortChange('quantity:desc');
    expect(lastNavigationParams()).toEqual({ sort: 'quantity', dir: 'desc', page: null });

    fixture.componentInstance.clearFilters();
    expect(lastNavigationParams()).toEqual({
      warehouse: null,
      lowStock: null,
      q: null,
      page: null,
    });
  });

  it('carga el detalle al pulsar una fila y abre el modal cuando llega', async () => {
    const fixture = await setup();
    const modal = TestBed.inject(ModalService);

    fixture.componentInstance.onRowDetailClick(inventorySummary({ id: 'inv-9' }));
    expect(state.loadInventoryById).toHaveBeenCalledWith('inv-9');

    state.selectedDetail.set(inventory({ id: 'inv-9' }));
    fixture.detectChanges();
    await fixture.whenStable();

    expect(modal.isOpen()).toBe(true);
    expect(modal.title()).toBe('Detalle de Inventario');
  });

  it('muestra el estado vacío con filtros activos', async () => {
    const fixture = await setup({ warehouse: 'wh-1', lowStock: 'true' });
    state.items.set([]);

    fixture.detectChanges();
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('No hay registros con los filtros seleccionados');
  });

  it('notifica el error general con un toast', async () => {
    const fixture = await setup();
    const toast = TestBed.inject(ToastService);
    const errorSpy = vi.spyOn(toast, 'error');

    state.generalError.set('No se pudo cargar el inventario');
    fixture.detectChanges();
    await fixture.whenStable();

    expect(errorSpy).toHaveBeenCalledWith('No se pudo cargar el inventario');
  });
});

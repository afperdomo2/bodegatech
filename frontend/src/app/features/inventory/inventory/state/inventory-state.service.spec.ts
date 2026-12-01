import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { InventoryStateService } from './inventory-state.service';
import { InventoryService } from '../../../../core/services/inventory.service';
import {
  appError,
  inventory,
  inventoryStats,
  inventorySummary,
  ok,
  pagedOk,
} from '../../../../../testing/fixtures';

describe('InventoryStateService', () => {
  let state: InventoryStateService;
  let inventoryService: {
    getAll: ReturnType<typeof vi.fn>;
    getStats: ReturnType<typeof vi.fn>;
    getById: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    inventoryService = { getAll: vi.fn(), getStats: vi.fn(), getById: vi.fn() };

    TestBed.configureTestingModule({
      providers: [InventoryStateService, { provide: InventoryService, useValue: inventoryService }],
    });
    state = TestBed.inject(InventoryStateService);
  });

  it('loadInventories carga items, paginación y filtros de bodega/stock bajo', () => {
    inventoryService.getAll.mockReturnValue(
      of(
        pagedOk([inventorySummary()], {
          currentPage: 2,
          pageSize: 5,
          totalElements: 6,
          totalPages: 2,
        }),
      ),
    );

    state.loadInventories(2, 5, 'wh-1', true, 'quantity', 'asc');

    expect(inventoryService.getAll).toHaveBeenCalledWith(
      2,
      5,
      'wh-1',
      undefined,
      true,
      'quantity',
      'asc',
      '',
    );
    expect(state.items()).toEqual([inventorySummary()]);
    expect(state.currentPage()).toBe(2);
    expect(state.pageSize()).toBe(5);
    expect(state.totalElements()).toBe(6);
    expect(state.totalPages()).toBe(2);
    expect(state.warehouseFilter()).toBe('wh-1');
    expect(state.lowStockFilter()).toBe(true);
    expect(state.isLoading()).toBe(false);
    expect(state.isLast()).toBe(true);
  });

  it('loadInventories expone el error y apaga isLoading', () => {
    inventoryService.getAll.mockReturnValue(
      throwError(() => appError({ message: 'Fallo inventario' })),
    );

    state.loadInventories();

    expect(state.generalError()).toBe('Fallo inventario');
    expect(state.isLoading()).toBe(false);
    expect(state.isEmpty()).toBe(true);
    expect(state.hasError()).toBe(true);
  });

  it('loadStats consulta las estadísticas de la bodega y las limpia si falla', () => {
    inventoryService.getStats.mockReturnValue(of(ok(inventoryStats())));
    state.loadStats('wh-1');

    expect(inventoryService.getStats).toHaveBeenCalledWith('wh-1');
    expect(state.stats()).toEqual(inventoryStats());

    inventoryService.getStats.mockReturnValue(throwError(() => appError()));
    state.loadStats('wh-1');
    expect(state.stats()).toBeNull();
  });

  it('loadInventoryById consulta el detalle y apaga isLoadingDetail', () => {
    inventoryService.getById.mockReturnValue(of(ok(inventory())));

    state.loadInventoryById('inv-1');

    expect(inventoryService.getById).toHaveBeenCalledWith('inv-1');
    expect(state.selectedDetail()).toEqual(inventory());
    expect(state.isLoadingDetail()).toBe(false);
  });

  it('loadInventoryById expone el error y apaga isLoadingDetail', () => {
    inventoryService.getById.mockReturnValue(
      throwError(() => appError({ message: 'No encontrado' })),
    );

    state.loadInventoryById('inv-1');

    expect(state.generalError()).toBe('No encontrado');
    expect(state.isLoadingDetail()).toBe(false);
  });

  it('clearErrors limpia el error y el detalle seleccionado', () => {
    inventoryService.getById.mockReturnValue(of(ok(inventory())));
    state.loadInventoryById('inv-1');
    inventoryService.getAll.mockReturnValue(throwError(() => appError({ message: 'Fallo' })));
    state.loadInventories();

    state.clearErrors();

    expect(state.generalError()).toBeNull();
    expect(state.selectedDetail()).toBeNull();
    expect(state.hasError()).toBe(false);
  });

  it('isEmpty refleja lista vacía sin carga y hasError solo con generalError', () => {
    expect(state.isEmpty()).toBe(true);
    expect(state.hasError()).toBe(false);

    inventoryService.getAll.mockReturnValue(of(pagedOk([])));
    state.loadInventories();

    expect(state.isEmpty()).toBe(true);
    expect(state.isLast()).toBe(true);
  });
});

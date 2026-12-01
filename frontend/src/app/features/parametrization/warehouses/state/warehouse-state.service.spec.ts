import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { WarehouseStateService } from './warehouse-state.service';
import { WarehouseService } from '../../../../core/services/warehouse.service';
import { appError, ok, pagedOk, statusStats, warehouse } from '../../../../../testing/fixtures';

describe('WarehouseStateService', () => {
  let state: WarehouseStateService;
  let warehouseService: {
    getAll: ReturnType<typeof vi.fn>;
    getStats: ReturnType<typeof vi.fn>;
    getById: ReturnType<typeof vi.fn>;
    create: ReturnType<typeof vi.fn>;
    update: ReturnType<typeof vi.fn>;
    delete: ReturnType<typeof vi.fn>;
  };

  const createRequest = {
    name: 'Bodega principal',
    code: 'BOD-01',
    location: 'Sede norte',
    description: 'Almacenamiento principal',
  };

  beforeEach(() => {
    warehouseService = {
      getAll: vi.fn(),
      getStats: vi.fn(),
      getById: vi.fn(),
      create: vi.fn(),
      update: vi.fn(),
      delete: vi.fn(),
    };

    TestBed.configureTestingModule({
      providers: [WarehouseStateService, { provide: WarehouseService, useValue: warehouseService }],
    });
    state = TestBed.inject(WarehouseStateService);
  });

  it('loadWarehouses carga items, paginación y filtro de estado', () => {
    warehouseService.getAll.mockReturnValue(
      of(pagedOk([warehouse()], { currentPage: 1, pageSize: 5, totalElements: 8, totalPages: 2 })),
    );

    state.loadWarehouses(1, 5, false, 'code', 'asc');

    expect(warehouseService.getAll).toHaveBeenCalledWith(1, 5, false, 'code', 'asc');
    expect(state.warehouses()).toEqual([warehouse()]);
    expect(state.currentPage()).toBe(1);
    expect(state.pageSize()).toBe(5);
    expect(state.totalElements()).toBe(8);
    expect(state.totalPages()).toBe(2);
    expect(state.isActiveFilter()).toBe(false);
    expect(state.isLoading()).toBe(false);
    expect(state.isLast()).toBe(false);
  });

  it('loadWarehouses expone el error y apaga isLoading', () => {
    warehouseService.getAll.mockReturnValue(
      throwError(() => appError({ message: 'Fallo bodegas' })),
    );

    state.loadWarehouses();

    expect(state.generalError()).toBe('Fallo bodegas');
    expect(state.isLoading()).toBe(false);
    expect(state.isEmpty()).toBe(true);
    expect(state.hasError()).toBe(true);
  });

  it('loadStats setea las estadísticas y las limpia si falla', () => {
    warehouseService.getStats.mockReturnValue(of(ok(statusStats())));
    state.loadStats();
    expect(state.stats()).toEqual(statusStats());

    warehouseService.getStats.mockReturnValue(throwError(() => appError()));
    state.loadStats();
    expect(state.stats()).toBeNull();
  });

  it('createWarehouse agrega la bodega, suma totales e incrementa operationSuccess', () => {
    warehouseService.create.mockReturnValue(of(ok(warehouse())));

    state.createWarehouse(createRequest);

    expect(warehouseService.create).toHaveBeenCalledWith(createRequest);
    expect(state.warehouses()).toEqual([warehouse()]);
    expect(state.totalElements()).toBe(1);
    expect(state.operationSuccess()).toBe(1);
    expect(state.isSaving()).toBe(false);
  });

  it('createWarehouse asigna fieldErrors ante un 400', () => {
    warehouseService.create.mockReturnValue(
      throwError(() =>
        appError({
          status: 400,
          message: 'Error de validación',
          fieldErrors: { code: 'Requerido' },
        }),
      ),
    );

    state.createWarehouse(createRequest);

    expect(state.fieldErrors()).toEqual({ code: 'Requerido' });
    expect(state.generalError()).toBeNull();
    expect(state.hasError()).toBe(true);
    expect(state.operationSuccess()).toBe(0);
    expect(state.isSaving()).toBe(false);
  });

  it('createWarehouse también asigna fieldErrors ante un 422', () => {
    warehouseService.create.mockReturnValue(
      throwError(() =>
        appError({ status: 422, message: 'No procesable', fieldErrors: { name: 'Ya existe' } }),
      ),
    );

    state.createWarehouse(createRequest);

    expect(state.fieldErrors()).toEqual({ name: 'Ya existe' });
    expect(state.generalError()).toBeNull();
    expect(state.isSaving()).toBe(false);
  });

  it('updateWarehouse reemplaza la bodega de la lista', () => {
    warehouseService.getAll.mockReturnValue(
      of(pagedOk([warehouse(), warehouse({ id: 'wh-2', name: 'Bodega sur' })])),
    );
    state.loadWarehouses();

    warehouseService.update.mockReturnValue(
      of(ok(warehouse({ id: 'wh-2', name: 'Bodega sur 2' }))),
    );
    state.updateWarehouse('wh-2', { name: 'Bodega sur 2' });

    expect(warehouseService.update).toHaveBeenCalledWith('wh-2', { name: 'Bodega sur 2' });
    expect(state.warehouses()[1].name).toBe('Bodega sur 2');
    expect(state.operationSuccess()).toBe(1);
    expect(state.isSaving()).toBe(false);
  });

  it('deleteWarehouse remueve la bodega y reporta el error', () => {
    warehouseService.getAll.mockReturnValue(
      of(pagedOk([warehouse(), warehouse({ id: 'wh-2' })], { totalElements: 2 })),
    );
    state.loadWarehouses();

    warehouseService.delete.mockReturnValue(of(void 0));
    state.deleteWarehouse('wh-1');

    expect(warehouseService.delete).toHaveBeenCalledWith('wh-1');
    expect(state.warehouses()).toEqual([warehouse({ id: 'wh-2' })]);
    expect(state.totalElements()).toBe(1);
    expect(state.operationSuccess()).toBe(1);
    expect(state.isDeleting()).toBe(false);

    warehouseService.delete.mockReturnValue(
      throwError(() => appError({ message: 'Bodega con inventario' })),
    );
    state.deleteWarehouse('wh-2');

    expect(state.generalError()).toBe('Bodega con inventario');
    expect(state.isDeleting()).toBe(false);
  });

  it('loadWarehouseById consulta el detalle y expone el error', () => {
    warehouseService.getById.mockReturnValue(of(ok(warehouse())));
    state.loadWarehouseById('wh-1');

    expect(warehouseService.getById).toHaveBeenCalledWith('wh-1');
    expect(state.selectedDetail()).toEqual(warehouse());
    expect(state.isLoadingDetail()).toBe(false);

    warehouseService.getById.mockReturnValue(
      throwError(() => appError({ message: 'No encontrada' })),
    );
    state.loadWarehouseById('wh-1');

    expect(state.generalError()).toBe('No encontrada');
    expect(state.isLoadingDetail()).toBe(false);
  });

  it('clearErrors limpia errores y detalle seleccionado', () => {
    warehouseService.getById.mockReturnValue(of(ok(warehouse())));
    state.loadWarehouseById('wh-1');
    warehouseService.getAll.mockReturnValue(throwError(() => appError({ message: 'Fallo' })));
    state.loadWarehouses();

    state.clearErrors();

    expect(state.fieldErrors()).toEqual({});
    expect(state.generalError()).toBeNull();
    expect(state.selectedDetail()).toBeNull();
    expect(state.hasError()).toBe(false);
  });
});

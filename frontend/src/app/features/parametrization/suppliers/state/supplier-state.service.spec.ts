import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { SupplierStateService } from './supplier-state.service';
import { SupplierService } from '../../../../core/services/supplier.service';
import { appError, ok, pagedOk, statusStats, supplier } from '../../../../../testing/fixtures';

describe('SupplierStateService', () => {
  let state: SupplierStateService;
  let supplierService: {
    getAll: ReturnType<typeof vi.fn>;
    getStats: ReturnType<typeof vi.fn>;
    getById: ReturnType<typeof vi.fn>;
    create: ReturnType<typeof vi.fn>;
    update: ReturnType<typeof vi.fn>;
    delete: ReturnType<typeof vi.fn>;
  };

  const createRequest = {
    name: 'Distribuidora Andina',
    nit: '900123456-7',
    contactName: 'Ana Pérez',
    email: 'compras@andina.com',
    phone: '3001234567',
    address: 'Calle 100 #20-30',
  };

  beforeEach(() => {
    supplierService = {
      getAll: vi.fn(),
      getStats: vi.fn(),
      getById: vi.fn(),
      create: vi.fn(),
      update: vi.fn(),
      delete: vi.fn(),
    };

    TestBed.configureTestingModule({
      providers: [SupplierStateService, { provide: SupplierService, useValue: supplierService }],
    });
    state = TestBed.inject(SupplierStateService);
  });

  it('loadSuppliers carga items, paginación y filtro de estado', () => {
    supplierService.getAll.mockReturnValue(
      of(pagedOk([supplier()], { currentPage: 2, pageSize: 5, totalElements: 9, totalPages: 2 })),
    );

    state.loadSuppliers(2, 5, true, 'name', 'asc');

    expect(supplierService.getAll).toHaveBeenCalledWith(2, 5, true, 'name', 'asc');
    expect(state.suppliers()).toEqual([supplier()]);
    expect(state.currentPage()).toBe(2);
    expect(state.pageSize()).toBe(5);
    expect(state.totalElements()).toBe(9);
    expect(state.totalPages()).toBe(2);
    expect(state.isActiveFilter()).toBe(true);
    expect(state.isLoading()).toBe(false);
    expect(state.isLast()).toBe(true);
  });

  it('loadSuppliers expone el error y apaga isLoading', () => {
    supplierService.getAll.mockReturnValue(
      throwError(() => appError({ message: 'Fallo proveedores' })),
    );

    state.loadSuppliers();

    expect(state.generalError()).toBe('Fallo proveedores');
    expect(state.isLoading()).toBe(false);
    expect(state.isEmpty()).toBe(true);
    expect(state.hasError()).toBe(true);
  });

  it('loadStats setea las estadísticas y las limpia si falla', () => {
    supplierService.getStats.mockReturnValue(of(ok(statusStats())));
    state.loadStats();
    expect(state.stats()).toEqual(statusStats());

    supplierService.getStats.mockReturnValue(throwError(() => appError()));
    state.loadStats();
    expect(state.stats()).toBeNull();
  });

  it('createSupplier agrega el proveedor, suma totales e incrementa operationSuccess', () => {
    supplierService.create.mockReturnValue(of(ok(supplier())));

    state.createSupplier(createRequest);

    expect(supplierService.create).toHaveBeenCalledWith(createRequest);
    expect(state.suppliers()).toEqual([supplier()]);
    expect(state.totalElements()).toBe(1);
    expect(state.operationSuccess()).toBe(1);
    expect(state.isSaving()).toBe(false);
  });

  it('createSupplier asigna fieldErrors ante un 400', () => {
    supplierService.create.mockReturnValue(
      throwError(() =>
        appError({
          status: 400,
          message: 'Error de validación',
          fieldErrors: { nit: 'Formato inválido' },
        }),
      ),
    );

    state.createSupplier(createRequest);

    expect(state.fieldErrors()).toEqual({ nit: 'Formato inválido' });
    expect(state.generalError()).toBeNull();
    expect(state.hasError()).toBe(true);
    expect(state.operationSuccess()).toBe(0);
    expect(state.isSaving()).toBe(false);
  });

  it('updateSupplier reemplaza el proveedor de la lista', () => {
    supplierService.getAll.mockReturnValue(
      of(pagedOk([supplier(), supplier({ id: 'sup-2', name: 'Insumos SAS' })])),
    );
    state.loadSuppliers();

    supplierService.update.mockReturnValue(
      of(ok(supplier({ id: 'sup-2', name: 'Insumos del Norte' }))),
    );
    state.updateSupplier('sup-2', { name: 'Insumos del Norte' });

    expect(supplierService.update).toHaveBeenCalledWith('sup-2', { name: 'Insumos del Norte' });
    expect(state.suppliers()[1].name).toBe('Insumos del Norte');
    expect(state.operationSuccess()).toBe(1);
    expect(state.isSaving()).toBe(false);
  });

  it('deleteSupplier remueve el proveedor y reporta el error', () => {
    supplierService.getAll.mockReturnValue(
      of(pagedOk([supplier(), supplier({ id: 'sup-2' })], { totalElements: 2 })),
    );
    state.loadSuppliers();

    supplierService.delete.mockReturnValue(of(void 0));
    state.deleteSupplier('sup-1');

    expect(supplierService.delete).toHaveBeenCalledWith('sup-1');
    expect(state.suppliers()).toEqual([supplier({ id: 'sup-2' })]);
    expect(state.totalElements()).toBe(1);
    expect(state.operationSuccess()).toBe(1);
    expect(state.isDeleting()).toBe(false);

    supplierService.delete.mockReturnValue(
      throwError(() => appError({ message: 'Proveedor en uso' })),
    );
    state.deleteSupplier('sup-2');

    expect(state.generalError()).toBe('Proveedor en uso');
    expect(state.isDeleting()).toBe(false);
  });

  it('loadSupplierById consulta el detalle y expone el error', () => {
    supplierService.getById.mockReturnValue(of(ok(supplier())));
    state.loadSupplierById('sup-1');

    expect(supplierService.getById).toHaveBeenCalledWith('sup-1');
    expect(state.selectedDetail()).toEqual(supplier());
    expect(state.isLoadingDetail()).toBe(false);

    supplierService.getById.mockReturnValue(
      throwError(() => appError({ message: 'No encontrado' })),
    );
    state.loadSupplierById('sup-1');

    expect(state.generalError()).toBe('No encontrado');
    expect(state.isLoadingDetail()).toBe(false);
  });

  it('clearErrors limpia errores y detalle seleccionado', () => {
    supplierService.getById.mockReturnValue(of(ok(supplier())));
    state.loadSupplierById('sup-1');
    supplierService.getAll.mockReturnValue(throwError(() => appError({ message: 'Fallo' })));
    state.loadSuppliers();

    state.clearErrors();

    expect(state.fieldErrors()).toEqual({});
    expect(state.generalError()).toBeNull();
    expect(state.selectedDetail()).toBeNull();
    expect(state.hasError()).toBe(false);
  });
});

import { TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';
import { MovementRegisterStateService } from './movement-register-state.service';
import { MovementService } from '../../../../core/services/movement.service';
import { WarehouseService } from '../../../../core/services/warehouse.service';
import { ProductService } from '../../../../core/services/product.service';
import { SupplierService } from '../../../../core/services/supplier.service';
import { MovementType } from '../../../../core/constants/movement-type.constants';
import {
  appError,
  movement,
  ok,
  pagedOk,
  product,
  supplier,
  warehouse,
} from '../../../../../testing/fixtures';

describe('MovementRegisterStateService', () => {
  let state: MovementRegisterStateService;
  let movementService: { create: ReturnType<typeof vi.fn> };
  let warehouseService: { getAll: ReturnType<typeof vi.fn> };
  let productService: { getAll: ReturnType<typeof vi.fn> };
  let supplierService: { getAll: ReturnType<typeof vi.fn> };

  const createRequest = {
    type: MovementType.PURCHASE_ENTRY,
    warehouseId: 'wh-1',
    details: [{ productId: 'prod-1', quantity: 2 }],
  };

  beforeEach(() => {
    movementService = { create: vi.fn() };
    warehouseService = { getAll: vi.fn() };
    productService = { getAll: vi.fn() };
    supplierService = { getAll: vi.fn() };

    TestBed.configureTestingModule({
      providers: [
        MovementRegisterStateService,
        { provide: MovementService, useValue: movementService },
        { provide: WarehouseService, useValue: warehouseService },
        { provide: ProductService, useValue: productService },
        { provide: SupplierService, useValue: supplierService },
      ],
    });
    state = TestBed.inject(MovementRegisterStateService);
  });

  it('loadFormOptions transforma bodegas, productos y proveedores a RichSelectOption', () => {
    warehouseService.getAll.mockReturnValue(
      of(
        pagedOk([
          warehouse(),
          warehouse({ id: 'wh-2', name: 'Bodega sur', code: 'BOD-02', location: null }),
        ]),
      ),
    );
    productService.getAll.mockReturnValue(
      of(
        pagedOk([
          product(),
          product({
            id: 'prod-2',
            name: 'Mouse',
            sku: 'MOU-001',
            categoryName: 'Accesorios',
            isActive: false,
          }),
        ]),
      ),
    );
    supplierService.getAll.mockReturnValue(of(pagedOk([supplier()])));

    state.loadFormOptions();

    expect(warehouseService.getAll).toHaveBeenCalledWith(1, 100, true);
    expect(productService.getAll).toHaveBeenCalledWith(1, 100, true);
    expect(supplierService.getAll).toHaveBeenCalledWith(1, 100, true);

    expect(state.warehouses()).toEqual([
      { value: 'wh-1', label: 'Bodega principal', sublabels: ['BOD-01', 'Sede norte'] },
      { value: 'wh-2', label: 'Bodega sur', sublabels: ['BOD-02', 'Sin ubicación'] },
    ]);
    expect(state.products()).toEqual([
      {
        value: 'prod-1',
        label: 'Laptop Lenovo ThinkPad',
        sublabels: ['LAP-ELE-0001', 'Electrónica'],
        badge: 'Activo',
        badgeColor: 'success',
      },
      {
        value: 'prod-2',
        label: 'Mouse',
        sublabels: ['MOU-001', 'Accesorios'],
        badge: 'Inactivo',
        badgeColor: 'warning',
      },
    ]);
    expect(state.suppliers()).toEqual([
      { value: 'sup-1', label: 'Distribuidora Andina', sublabels: ['900123456-7'] },
    ]);
    expect(state.isLoadingOptions()).toBe(false);
  });

  it('loadFormOptions mantiene isLoadingOptions hasta que termina la última carga', () => {
    warehouseService.getAll.mockReturnValue(of(pagedOk([warehouse()])));
    productService.getAll.mockReturnValue(of(pagedOk([product()])));
    const suppliers$ = new Subject<unknown>();
    supplierService.getAll.mockReturnValue(suppliers$);

    state.loadFormOptions();

    expect(state.isLoadingOptions()).toBe(true);

    suppliers$.next(pagedOk([supplier()]));
    suppliers$.complete();

    expect(state.isLoadingOptions()).toBe(false);
    expect(state.suppliers()).toHaveLength(1);
  });

  it('loadFormOptions reporta el error del proveedor y apaga isLoadingOptions', () => {
    warehouseService.getAll.mockReturnValue(of(pagedOk([warehouse()])));
    productService.getAll.mockReturnValue(of(pagedOk([product()])));
    supplierService.getAll.mockReturnValue(
      throwError(() => appError({ message: 'Fallo proveedores' })),
    );

    state.loadFormOptions();

    expect(state.generalError()).toBe('Fallo proveedores');
    expect(state.isLoadingOptions()).toBe(false);
  });

  it('loadFormOptions reporta el error de productos sin bloquear las demás opciones', () => {
    warehouseService.getAll.mockReturnValue(of(pagedOk([warehouse()])));
    productService.getAll.mockReturnValue(
      throwError(() => appError({ message: 'Fallo productos' })),
    );
    supplierService.getAll.mockReturnValue(of(pagedOk([supplier()])));

    state.loadFormOptions();

    expect(state.generalError()).toBe('Fallo productos');
    expect(state.warehouses()).toHaveLength(1);
    expect(state.products()).toEqual([]);
    expect(state.suppliers()).toHaveLength(1);
    expect(state.isLoadingOptions()).toBe(false);
  });

  it('createMovement registra el movimiento e incrementa operationSuccess', () => {
    movementService.create.mockReturnValue(of(ok(movement())));

    state.createMovement(createRequest);

    expect(movementService.create).toHaveBeenCalledWith(createRequest, expect.any(String));
    expect(state.operationSuccess()).toBe(1);
    expect(state.isSubmitting()).toBe(false);
    expect(state.fieldErrors()).toEqual({});
    expect(state.generalError()).toBeNull();
    expect(state.hasError()).toBe(false);
  });

  it('createMovement reutiliza la clave de idempotencia al reintentar el mismo cuerpo', () => {
    movementService.create.mockReturnValue(
      throwError(() => appError({ status: 0, message: 'Sin conexión' })),
    );
    state.createMovement(createRequest);

    movementService.create.mockReturnValue(of(ok(movement())));
    state.createMovement(createRequest);

    const firstKey = movementService.create.mock.calls[0][1];
    const secondKey = movementService.create.mock.calls[1][1];
    expect(secondKey).toBe(firstKey);
  });

  it('createMovement genera una clave nueva cuando cambia el cuerpo', () => {
    movementService.create.mockReturnValue(of(ok(movement())));
    state.createMovement(createRequest);
    state.createMovement({ ...createRequest, details: [{ productId: 'prod-1', quantity: 3 }] });

    const firstKey = movementService.create.mock.calls[0][1];
    const secondKey = movementService.create.mock.calls[1][1];
    expect(secondKey).not.toBe(firstKey);
  });

  it('createMovement genera una clave nueva tras un envío correcto', () => {
    movementService.create.mockReturnValue(of(ok(movement())));
    state.createMovement(createRequest);
    state.createMovement(createRequest);

    const firstKey = movementService.create.mock.calls[0][1];
    const secondKey = movementService.create.mock.calls[1][1];
    expect(secondKey).not.toBe(firstKey);
  });

  it('createMovement ignora un segundo envío mientras hay uno en vuelo', () => {
    const request$ = new Subject<unknown>();
    movementService.create.mockReturnValue(request$);

    state.createMovement(createRequest);
    state.createMovement(createRequest);

    expect(movementService.create).toHaveBeenCalledTimes(1);

    request$.next(ok(movement()));
    request$.complete();
  });

  it('createMovement marca isSubmitting mientras la petición está en vuelo', () => {
    const request$ = new Subject<unknown>();
    movementService.create.mockReturnValue(request$);

    state.createMovement(createRequest);

    expect(state.isSubmitting()).toBe(true);

    request$.next(ok(movement()));
    request$.complete();

    expect(state.isSubmitting()).toBe(false);
    expect(state.operationSuccess()).toBe(1);
  });

  it('createMovement asigna fieldErrors ante un 400', () => {
    movementService.create.mockReturnValue(
      throwError(() =>
        appError({
          status: 400,
          message: 'Error de validación',
          fieldErrors: { details: 'Debe agregar al menos un producto' },
        }),
      ),
    );

    state.createMovement(createRequest);

    expect(state.fieldErrors()).toEqual({ details: 'Debe agregar al menos un producto' });
    expect(state.generalError()).toBeNull();
    expect(state.hasError()).toBe(true);
    expect(state.isSubmitting()).toBe(false);
    expect(state.operationSuccess()).toBe(0);
  });

  it('createMovement usa generalError ante un 409', () => {
    movementService.create.mockReturnValue(
      throwError(() => appError({ message: 'Stock insuficiente' })),
    );

    state.createMovement(createRequest);

    expect(state.generalError()).toBe('Stock insuficiente');
    expect(state.fieldErrors()).toEqual({});
    expect(state.isSubmitting()).toBe(false);
  });

  it('clearErrors y clearOperationSuccess resetean el estado de la pantalla', () => {
    movementService.create.mockReturnValue(
      throwError(() => appError({ status: 400, message: 'x', fieldErrors: { type: 'Requerido' } })),
    );
    state.createMovement(createRequest);

    state.clearErrors();
    expect(state.fieldErrors()).toEqual({});
    expect(state.generalError()).toBeNull();

    movementService.create.mockReturnValue(of(ok(movement())));
    state.createMovement(createRequest);
    expect(state.operationSuccess()).toBe(1);

    state.clearOperationSuccess();
    expect(state.operationSuccess()).toBe(0);
  });
});

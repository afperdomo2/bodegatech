import { TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';
import { ProductStateService } from './product-state.service';
import { ProductService } from '../../../../core/services/product.service';
import { CategoryService } from '../../../../core/services/category.service';
import { UnitService } from '../../../../core/services/unit.service';
import { SupplierService } from '../../../../core/services/supplier.service';
import {
  appError,
  category,
  ok,
  pagedOk,
  product,
  productDetail,
  productStats,
  supplier,
  unit,
} from '../../../../../testing/fixtures';

describe('ProductStateService', () => {
  let state: ProductStateService;
  let productService: {
    getAll: ReturnType<typeof vi.fn>;
    getStats: ReturnType<typeof vi.fn>;
    getById: ReturnType<typeof vi.fn>;
    create: ReturnType<typeof vi.fn>;
    update: ReturnType<typeof vi.fn>;
    delete: ReturnType<typeof vi.fn>;
  };
  let categoryService: { getAll: ReturnType<typeof vi.fn> };
  let unitService: { getAll: ReturnType<typeof vi.fn> };
  let supplierService: { getAll: ReturnType<typeof vi.fn> };

  const createRequest = {
    name: 'Laptop',
    salePrice: 100,
    categoryId: 'cat-1',
    unitId: 'unit-1',
  };

  beforeEach(() => {
    productService = {
      getAll: vi.fn(),
      getStats: vi.fn(),
      getById: vi.fn(),
      create: vi.fn(),
      update: vi.fn(),
      delete: vi.fn(),
    };
    categoryService = { getAll: vi.fn() };
    unitService = { getAll: vi.fn() };
    supplierService = { getAll: vi.fn() };

    TestBed.configureTestingModule({
      providers: [
        ProductStateService,
        { provide: ProductService, useValue: productService },
        { provide: CategoryService, useValue: categoryService },
        { provide: UnitService, useValue: unitService },
        { provide: SupplierService, useValue: supplierService },
      ],
    });
    state = TestBed.inject(ProductStateService);
  });

  it('loadProducts carga items, paginación y filtro de estado', () => {
    const request$ = new Subject<unknown>();
    productService.getAll.mockReturnValue(request$);

    state.loadProducts(2, 5, true, 'name', 'asc');

    expect(productService.getAll).toHaveBeenCalledWith(2, 5, true, 'name', 'asc', '');
    expect(state.isLoading()).toBe(true);

    request$.next(
      pagedOk([product()], { currentPage: 2, pageSize: 5, totalElements: 7, totalPages: 2 }),
    );
    request$.complete();

    expect(state.products()).toEqual([product()]);
    expect(state.currentPage()).toBe(2);
    expect(state.pageSize()).toBe(5);
    expect(state.totalElements()).toBe(7);
    expect(state.totalPages()).toBe(2);
    expect(state.isActiveFilter()).toBe(true);
    expect(state.isLoading()).toBe(false);
    expect(state.isLast()).toBe(true);
  });

  it('loadProducts expone el error y apaga isLoading', () => {
    productService.getAll.mockReturnValue(
      throwError(() => appError({ message: 'No se pudo cargar' })),
    );

    state.loadProducts();

    expect(state.generalError()).toBe('No se pudo cargar');
    expect(state.isLoading()).toBe(false);
    expect(state.hasError()).toBe(true);
    expect(state.isEmpty()).toBe(true);
  });

  it('loadStats setea las estadísticas y las limpia si falla', () => {
    productService.getStats.mockReturnValue(of(ok(productStats())));
    state.loadStats();
    expect(state.stats()).toEqual(productStats());

    productService.getStats.mockReturnValue(throwError(() => appError()));
    state.loadStats();
    expect(state.stats()).toBeNull();
  });

  it('loadFormDependencies carga categorías, unidades y proveedores en paralelo', () => {
    categoryService.getAll.mockReturnValue(of(pagedOk([category()])));
    unitService.getAll.mockReturnValue(of(pagedOk([unit()])));
    supplierService.getAll.mockReturnValue(of(pagedOk([supplier()])));

    state.loadFormDependencies();

    expect(categoryService.getAll).toHaveBeenCalledWith(1, 1000, true);
    expect(unitService.getAll).toHaveBeenCalledWith(1, 1000, true);
    expect(supplierService.getAll).toHaveBeenCalledWith(1, 1000, true);
    expect(state.categories()).toEqual([category()]);
    expect(state.units()).toEqual([unit()]);
    expect(state.suppliers()).toEqual([supplier()]);
    expect(state.isLoadingFormDeps()).toBe(false);
  });

  it('loadFormDependencies apaga isLoadingFormDeps y reporta el error del forkJoin', () => {
    categoryService.getAll.mockReturnValue(of(pagedOk([category()])));
    unitService.getAll.mockReturnValue(of(pagedOk([unit()])));
    supplierService.getAll.mockReturnValue(
      throwError(() => appError({ message: 'Fallo de apoyo' })),
    );

    state.loadFormDependencies();

    expect(state.generalError()).toBe('Fallo de apoyo');
    expect(state.isLoadingFormDeps()).toBe(false);
  });

  it('createProduct agrega el producto, suma totales y marca operación exitosa', () => {
    productService.create.mockReturnValue(of(ok(product())));

    state.createProduct(createRequest);

    expect(productService.create).toHaveBeenCalledWith(createRequest);
    expect(state.products()).toEqual([product()]);
    expect(state.totalElements()).toBe(1);
    expect(state.operationSuccess()).toBe(1);
    expect(state.isSaving()).toBe(false);
  });

  it('createProduct asigna fieldErrors ante un 400 de validación', () => {
    productService.create.mockReturnValue(
      throwError(() =>
        appError({
          status: 400,
          message: 'Error de validación',
          fieldErrors: { name: 'Requerido' },
        }),
      ),
    );

    state.createProduct(createRequest);

    expect(state.fieldErrors()).toEqual({ name: 'Requerido' });
    expect(state.generalError()).toBeNull();
    expect(state.hasError()).toBe(true);
    expect(state.isSaving()).toBe(false);
    expect(state.operationSuccess()).toBe(0);
  });

  it('createProduct usa generalError ante un 409', () => {
    productService.create.mockReturnValue(throwError(() => appError({ message: 'SKU duplicado' })));

    state.createProduct(createRequest);

    expect(state.generalError()).toBe('SKU duplicado');
    expect(state.fieldErrors()).toEqual({});
    expect(state.isSaving()).toBe(false);
  });

  it('createProduct ignora una segunda llamada mientras isSaving está activo', () => {
    const request$ = new Subject<unknown>();
    productService.create.mockReturnValue(request$);

    state.createProduct(createRequest);
    state.createProduct(createRequest);

    expect(productService.create).toHaveBeenCalledTimes(1);
    expect(state.isSaving()).toBe(true);

    request$.next(ok(product()));
    request$.complete();

    expect(state.isSaving()).toBe(false);
    expect(state.operationSuccess()).toBe(1);
  });

  it('updateProduct reemplaza el producto de la lista e incrementa operationSuccess', () => {
    productService.getAll.mockReturnValue(
      of(pagedOk([product(), product({ id: 'prod-2', name: 'Mouse' })])),
    );
    state.loadProducts();

    productService.update.mockReturnValue(
      of(ok(product({ id: 'prod-2', name: 'Mouse inalámbrico' }))),
    );
    state.updateProduct('prod-2', { name: 'Mouse inalámbrico' });

    expect(productService.update).toHaveBeenCalledWith('prod-2', { name: 'Mouse inalámbrico' });
    expect(state.products()[1].name).toBe('Mouse inalámbrico');
    expect(state.operationSuccess()).toBe(1);
    expect(state.isSaving()).toBe(false);
  });

  it('deleteProduct remueve el producto y decrementa totalElements', () => {
    productService.getAll.mockReturnValue(
      of(pagedOk([product(), product({ id: 'prod-2' })], { totalElements: 2 })),
    );
    state.loadProducts();

    productService.delete.mockReturnValue(of(void 0));

    state.deleteProduct('prod-1');

    expect(productService.delete).toHaveBeenCalledWith('prod-1');
    expect(state.products()).toEqual([product({ id: 'prod-2' })]);
    expect(state.totalElements()).toBe(1);
    expect(state.operationSuccess()).toBe(1);
    expect(state.isDeleting()).toBe(false);
  });

  it('deleteProduct reporta el error y apaga isDeleting', () => {
    productService.delete.mockReturnValue(
      throwError(() => appError({ message: 'Producto en uso' })),
    );

    state.deleteProduct('prod-1');

    expect(state.generalError()).toBe('Producto en uso');
    expect(state.isDeleting()).toBe(false);
    expect(state.operationSuccess()).toBe(0);
  });

  it('loadProductById consulta el detalle y limpia el detalle previo si falla', () => {
    productService.getById.mockReturnValue(of(ok(productDetail())));
    state.loadProductById('prod-1');
    expect(productService.getById).toHaveBeenCalledWith('prod-1');
    expect(state.selectedDetail()).toEqual(productDetail());
    expect(state.isLoadingDetail()).toBe(false);

    productService.getById.mockReturnValue(
      throwError(() => appError({ message: 'No encontrado' })),
    );
    state.loadProductById('prod-1');

    expect(state.selectedDetail()).toBeNull();
    expect(state.generalError()).toBe('No encontrado');
    expect(state.isLoadingDetail()).toBe(false);
  });

  it('clearErrors limpia errores y clearSelectedDetail limpia el detalle', () => {
    productService.create.mockReturnValue(
      throwError(() => appError({ status: 400, message: 'x', fieldErrors: { name: 'Requerido' } })),
    );
    state.createProduct(createRequest);
    productService.getById.mockReturnValue(of(ok(productDetail())));
    state.loadProductById('prod-1');

    state.clearErrors();
    expect(state.fieldErrors()).toEqual({});
    expect(state.generalError()).toBeNull();
    expect(state.hasError()).toBe(false);

    state.clearSelectedDetail();
    expect(state.selectedDetail()).toBeNull();
  });
});

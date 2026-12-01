import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { CategoryStateService } from './category-state.service';
import { CategoryService } from '../../../../core/services/category.service';
import {
  appError,
  category,
  categoryDetail,
  ok,
  pagedOk,
  statusStats,
} from '../../../../../testing/fixtures';

describe('CategoryStateService', () => {
  let state: CategoryStateService;
  let categoryService: {
    getAll: ReturnType<typeof vi.fn>;
    getStats: ReturnType<typeof vi.fn>;
    getById: ReturnType<typeof vi.fn>;
    create: ReturnType<typeof vi.fn>;
    update: ReturnType<typeof vi.fn>;
    delete: ReturnType<typeof vi.fn>;
  };

  const createRequest = { name: 'Herramientas' };

  beforeEach(() => {
    categoryService = {
      getAll: vi.fn(),
      getStats: vi.fn(),
      getById: vi.fn(),
      create: vi.fn(),
      update: vi.fn(),
      delete: vi.fn(),
    };

    TestBed.configureTestingModule({
      providers: [CategoryStateService, { provide: CategoryService, useValue: categoryService }],
    });
    state = TestBed.inject(CategoryStateService);
  });

  it('loadCategories carga items, paginación y filtro de estado', () => {
    categoryService.getAll.mockReturnValue(
      of(pagedOk([category()], { currentPage: 1, pageSize: 5, totalElements: 6, totalPages: 2 })),
    );

    state.loadCategories(1, 5, false, 'name', 'asc');

    expect(categoryService.getAll).toHaveBeenCalledWith(1, 5, false, 'name', 'asc');
    expect(state.categories()).toEqual([category()]);
    expect(state.currentPage()).toBe(1);
    expect(state.pageSize()).toBe(5);
    expect(state.totalElements()).toBe(6);
    expect(state.totalPages()).toBe(2);
    expect(state.isActiveFilter()).toBe(false);
    expect(state.isLoading()).toBe(false);
    expect(state.isLast()).toBe(false);
  });

  it('loadCategories expone el error, apaga isLoading y queda vacío', () => {
    categoryService.getAll.mockReturnValue(
      throwError(() => appError({ message: 'Fallo categorías' })),
    );

    state.loadCategories();

    expect(state.generalError()).toBe('Fallo categorías');
    expect(state.isLoading()).toBe(false);
    expect(state.isEmpty()).toBe(true);
    expect(state.hasError()).toBe(true);
  });

  it('loadStats setea las estadísticas y las limpia si falla', () => {
    categoryService.getStats.mockReturnValue(of(ok(statusStats())));
    state.loadStats();
    expect(state.stats()).toEqual(statusStats());

    categoryService.getStats.mockReturnValue(throwError(() => appError()));
    state.loadStats();
    expect(state.stats()).toBeNull();
  });

  it('createCategory agrega la categoría, suma totales e incrementa operationSuccess', () => {
    categoryService.create.mockReturnValue(of(ok(category())));

    state.createCategory(createRequest);

    expect(categoryService.create).toHaveBeenCalledWith(createRequest);
    expect(state.categories()).toEqual([category()]);
    expect(state.totalElements()).toBe(1);
    expect(state.operationSuccess()).toBe(1);
    expect(state.isSaving()).toBe(false);
  });

  it('createCategory asigna fieldErrors ante un 400', () => {
    categoryService.create.mockReturnValue(
      throwError(() =>
        appError({
          status: 400,
          message: 'Error de validación',
          fieldErrors: { name: 'Requerido' },
        }),
      ),
    );

    state.createCategory(createRequest);

    expect(state.fieldErrors()).toEqual({ name: 'Requerido' });
    expect(state.generalError()).toBeNull();
    expect(state.hasError()).toBe(true);
    expect(state.operationSuccess()).toBe(0);
    expect(state.isSaving()).toBe(false);
  });

  it('createCategory usa generalError ante un 409', () => {
    categoryService.create.mockReturnValue(
      throwError(() => appError({ message: 'Categoría duplicada' })),
    );

    state.createCategory(createRequest);

    expect(state.generalError()).toBe('Categoría duplicada');
    expect(state.fieldErrors()).toEqual({});
    expect(state.isSaving()).toBe(false);
  });

  it('updateCategory reemplaza la categoría de la lista', () => {
    categoryService.getAll.mockReturnValue(
      of(pagedOk([category(), category({ id: 'cat-2', name: 'Oficina' })])),
    );
    state.loadCategories();

    categoryService.update.mockReturnValue(of(ok(category({ id: 'cat-2', name: 'Papelería' }))));
    state.updateCategory('cat-2', { name: 'Papelería' });

    expect(categoryService.update).toHaveBeenCalledWith('cat-2', { name: 'Papelería' });
    expect(state.categories()[1].name).toBe('Papelería');
    expect(state.operationSuccess()).toBe(1);
    expect(state.isSaving()).toBe(false);
  });

  it('deleteCategory remueve la categoría y reporta el 409 si está en uso', () => {
    categoryService.getAll.mockReturnValue(
      of(pagedOk([category(), category({ id: 'cat-2' })], { totalElements: 2 })),
    );
    state.loadCategories();

    categoryService.delete.mockReturnValue(of(void 0));
    state.deleteCategory('cat-1');

    expect(categoryService.delete).toHaveBeenCalledWith('cat-1');
    expect(state.categories()).toEqual([category({ id: 'cat-2' })]);
    expect(state.totalElements()).toBe(1);
    expect(state.operationSuccess()).toBe(1);
    expect(state.isDeleting()).toBe(false);

    categoryService.delete.mockReturnValue(
      throwError(() =>
        appError({
          message: 'Categoría con productos asignados',
          categoryName: 'Electrónica',
          productCount: 3,
        }),
      ),
    );
    state.deleteCategory('cat-2');

    expect(state.generalError()).toBe('Categoría con productos asignados');
    expect(state.isDeleting()).toBe(false);
    expect(state.operationSuccess()).toBe(1);
  });

  it('loadCategoryById consulta el detalle y expone el error sin dejar isLoadingDetail activo', () => {
    categoryService.getById.mockReturnValue(of(ok(categoryDetail())));
    state.loadCategoryById('cat-1');

    expect(categoryService.getById).toHaveBeenCalledWith('cat-1');
    expect(state.selectedDetail()).toEqual(categoryDetail());
    expect(state.isLoadingDetail()).toBe(false);

    categoryService.getById.mockReturnValue(
      throwError(() => appError({ message: 'No encontrada' })),
    );
    state.loadCategoryById('cat-1');

    expect(state.generalError()).toBe('No encontrada');
    expect(state.isLoadingDetail()).toBe(false);
  });

  it('clearErrors limpia errores y detalle seleccionado', () => {
    categoryService.getById.mockReturnValue(of(ok(categoryDetail())));
    state.loadCategoryById('cat-1');
    categoryService.getAll.mockReturnValue(throwError(() => appError({ message: 'Fallo' })));
    state.loadCategories();

    state.clearErrors();

    expect(state.fieldErrors()).toEqual({});
    expect(state.generalError()).toBeNull();
    expect(state.selectedDetail()).toBeNull();
    expect(state.hasError()).toBe(false);
  });
});

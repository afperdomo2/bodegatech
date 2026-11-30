import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import type { Params } from '@angular/router';
import { vi } from 'vitest';
import type { CategoryDetail, CategoryDto } from '../../../../../core/models/category.models';
import type { StatusStatsDto } from '../../../../../core/models/api.models';
import { ModalService } from '../../../../../shared/services/modal.service';
import { ToastService } from '../../../../../shared/services/toast.service';
import { mockRouterQuery, type RouterQueryStub } from '../../../../../../testing/mocks';
import { category, statusStats } from '../../../../../../testing/fixtures';
import { CategoryStateService } from '../../state/category-state.service';
import { CategoriesComponent } from './categories';

function createStateMock() {
  const categories = signal<CategoryDto[]>([category()]);
  const isLoading = signal(false);
  const isSaving = signal(false);
  const isDeleting = signal(false);
  const isLoadingDetail = signal(false);
  const selectedDetail = signal<CategoryDetail | null>(null);
  const generalError = signal<string | null>(null);
  const fieldErrors = signal<Record<string, string>>({});
  const stats = signal<StatusStatsDto | null>(statusStats());
  const operationSuccess = signal(0);
  const pageSize = signal(10);
  const totalElements = signal(1);

  return {
    categories,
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
    isEmpty: computed(() => categories().length === 0 && !isLoading()),
    loadCategories: vi.fn(),
    loadStats: vi.fn(),
    loadCategoryById: vi.fn(),
    createCategory: vi.fn(),
    updateCategory: vi.fn(),
    deleteCategory: vi.fn(),
    clearErrors: vi.fn(),
  };
}

type StateMock = ReturnType<typeof createStateMock>;

describe('CategoriesComponent', () => {
  let state: StateMock;
  let routerStub: RouterQueryStub;

  async function setup(params: Params = {}) {
    routerStub = mockRouterQuery(params);
    state = createStateMock();

    await TestBed.configureTestingModule({
      imports: [CategoriesComponent],
      providers: [
        { provide: CategoryStateService, useValue: state },
        { provide: Router, useValue: routerStub.router },
        { provide: ActivatedRoute, useValue: routerStub.route },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(CategoriesComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    return fixture;
  }

  function lastNavigationParams(): Record<string, unknown> {
    const calls = vi.mocked(routerStub.router.navigate).mock.calls;
    return (calls.at(-1)?.[1] as { queryParams: Record<string, unknown> }).queryParams;
  }

  it('carga el listado con los valores de la URL al iniciar', async () => {
    await setup({ page: '2', status: 'inactive', sort: 'name', dir: 'asc' });

    expect(state.loadCategories).toHaveBeenCalledWith(2, 10, false, 'name', 'asc');
  });

  it('usa los valores por defecto cuando la URL no trae parámetros', async () => {
    await setup();

    expect(state.loadCategories).toHaveBeenCalledWith(1, 10, null, 'createdAt', 'desc');
  });

  it('recarga el listado cuando cambian los query params', async () => {
    const fixture = await setup();
    state.loadCategories.mockClear();

    routerStub.setParams({ page: '3', status: 'active' });
    fixture.detectChanges();
    await fixture.whenStable();

    expect(state.loadCategories).toHaveBeenCalledWith(3, 10, true, 'createdAt', 'desc');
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

  it('navega al cambiar el filtro de estado y resetea la página', async () => {
    const fixture = await setup();

    fixture.componentInstance.onIsActiveFilterChange('inactive');
    expect(lastNavigationParams()).toEqual({ status: 'inactive', page: null });

    fixture.componentInstance.onIsActiveFilterChange('all');
    expect(lastNavigationParams()).toEqual({ status: null, page: null });
  });

  it('navega al cambiar el orden y resetea la página', async () => {
    const fixture = await setup();

    fixture.componentInstance.onSortChange('name:desc');
    expect(lastNavigationParams()).toEqual({ sort: 'name', dir: 'desc', page: null });

    fixture.componentInstance.onSortChange('createdAt:asc');
    expect(lastNavigationParams()).toEqual({ sort: null, dir: 'asc', page: null });
  });

  it('limpia el orden desde el header cuando se desactiva', async () => {
    const fixture = await setup();

    fixture.componentInstance.onHeaderSort({ field: 'name', direction: null });

    expect(lastNavigationParams()).toEqual({ sort: null, dir: null, page: null });
  });

  it('abre la edición cargando el detalle por id (regresión trampa 4)', async () => {
    const fixture = await setup();
    const modal = TestBed.inject(ModalService);

    fixture.componentInstance.onEditClick(category({ id: 'cat-9' }));

    expect(state.loadCategoryById).toHaveBeenCalledWith('cat-9');
    expect(modal.isOpen()).toBe(true);
    expect(modal.title()).toBe('Editar Categoría');
    expect(fixture.componentInstance.selectedCategory()?.id).toBe('cat-9');
  });

  it('no crea la categoría si el nombre está vacío', async () => {
    const fixture = await setup();

    const result = fixture.componentInstance.confirmCreateCategory();

    expect(result).toBe(false);
    expect(state.createCategory).not.toHaveBeenCalled();
    expect(fixture.componentInstance.nameTouched()).toBe(true);
  });

  it('muestra el estado vacío por defecto sin registros', async () => {
    const fixture = await setup();
    state.categories.set([]);

    fixture.detectChanges();
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('No hay categorías registradas');
  });

  it('notifica el error general con un toast', async () => {
    const fixture = await setup();
    const toast = TestBed.inject(ToastService);
    const errorSpy = vi.spyOn(toast, 'error');

    state.generalError.set('No se pudieron cargar las categorías');
    fixture.detectChanges();
    await fixture.whenStable();

    expect(errorSpy).toHaveBeenCalledWith('No se pudieron cargar las categorías');
  });
});

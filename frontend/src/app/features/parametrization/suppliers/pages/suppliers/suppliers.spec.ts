import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import type { Params } from '@angular/router';
import { vi } from 'vitest';
import type {
  SupplierDetail,
  SupplierDto,
} from '../../../../../core/models/responses/supplier.responses';
import type { StatusStatsDto } from '../../../../../core/models/api.models';
import { ModalService } from '../../../../../shared/services/modal.service';
import { ToastService } from '../../../../../shared/services/toast.service';
import { mockRouterQuery, type RouterQueryStub } from '../../../../../../testing/mocks';
import { statusStats, supplier } from '../../../../../../testing/fixtures';
import { SupplierStateService } from '../../state/supplier-state.service';
import { SuppliersComponent } from './suppliers';

function createStateMock() {
  const suppliers = signal<SupplierDto[]>([supplier()]);
  const isLoading = signal(false);
  const isSaving = signal(false);
  const isDeleting = signal(false);
  const isLoadingDetail = signal(false);
  const selectedDetail = signal<SupplierDetail | null>(null);
  const generalError = signal<string | null>(null);
  const fieldErrors = signal<Record<string, string>>({});
  const stats = signal<StatusStatsDto | null>(statusStats());
  const operationSuccess = signal(0);
  const pageSize = signal(10);
  const totalElements = signal(1);

  return {
    suppliers,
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
    isEmpty: computed(() => suppliers().length === 0 && !isLoading()),
    loadSuppliers: vi.fn(),
    loadStats: vi.fn(),
    loadSupplierById: vi.fn(),
    createSupplier: vi.fn(),
    updateSupplier: vi.fn(),
    deleteSupplier: vi.fn(),
    clearErrors: vi.fn(),
  };
}

type StateMock = ReturnType<typeof createStateMock>;

describe('SuppliersComponent', () => {
  let state: StateMock;
  let routerStub: RouterQueryStub;

  async function setup(params: Params = {}) {
    routerStub = mockRouterQuery(params);
    state = createStateMock();

    await TestBed.configureTestingModule({
      imports: [SuppliersComponent],
      providers: [
        { provide: SupplierStateService, useValue: state },
        { provide: Router, useValue: routerStub.router },
        { provide: ActivatedRoute, useValue: routerStub.route },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(SuppliersComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    return fixture;
  }

  function lastNavigationParams(): Record<string, unknown> {
    const calls = vi.mocked(routerStub.router.navigate).mock.calls;
    return (calls.at(-1)?.[1] as { queryParams: Record<string, unknown> }).queryParams;
  }

  it('carga el listado con los valores de la URL al iniciar', async () => {
    await setup({ page: '2', status: 'active', sort: 'nit', dir: 'asc' });

    expect(state.loadSuppliers).toHaveBeenCalledWith(2, 10, true, 'nit', 'asc');
  });

  it('usa los valores por defecto cuando la URL no trae parámetros', async () => {
    await setup();

    expect(state.loadSuppliers).toHaveBeenCalledWith(1, 10, null, 'createdAt', 'desc');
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

  it('navega al cambiar el orden y resetea la página', async () => {
    const fixture = await setup();

    fixture.componentInstance.onSortChange('name:asc');
    expect(lastNavigationParams()).toEqual({ sort: 'name', dir: 'asc', page: null });

    fixture.componentInstance.onSortChange('createdAt:desc');
    expect(lastNavigationParams()).toEqual({ sort: null, dir: 'desc', page: null });
  });

  it('abre la edición cargando el detalle por id (regresión trampa 4)', async () => {
    const fixture = await setup();
    const modal = TestBed.inject(ModalService);

    fixture.componentInstance.onEditClick(supplier({ id: 'sup-9' }));
    expect(state.loadSupplierById).toHaveBeenCalledWith('sup-9');
    expect(fixture.componentInstance.selectedSupplier()?.id).toBe('sup-9');

    state.selectedDetail.set(supplier({ id: 'sup-9', name: 'Insumos del Norte' }));
    fixture.detectChanges();
    await fixture.whenStable();

    expect(modal.isOpen()).toBe(true);
    expect(modal.title()).toBe('Editar: Insumos del Norte');
  });

  it('muestra el estado vacío por defecto sin registros', async () => {
    const fixture = await setup();
    state.suppliers.set([]);

    fixture.detectChanges();
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('No hay proveedores registrados');
  });

  it('notifica el error general con un toast', async () => {
    const fixture = await setup();
    const toast = TestBed.inject(ToastService);
    const errorSpy = vi.spyOn(toast, 'error');

    state.generalError.set('No se pudieron cargar los proveedores');
    fixture.detectChanges();
    await fixture.whenStable();

    expect(errorSpy).toHaveBeenCalledWith('No se pudieron cargar los proveedores');
  });
});

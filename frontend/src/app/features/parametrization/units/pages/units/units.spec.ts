import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import type { Params } from '@angular/router';
import { vi } from 'vitest';
import type {
  MeasurementUnitDetail,
  MeasurementUnitDto,
  MeasurementUnitRelatedDto,
} from '../../../../../core/models/responses/unit.responses';
import type { StatusStatsDto } from '../../../../../core/models/api.models';
import { UnitType } from '../../../../../core/constants/unit-type.constants';
import { ModalService } from '../../../../../shared/services/modal.service';
import { ToastService } from '../../../../../shared/services/toast.service';
import { mockRouterQuery, type RouterQueryStub } from '../../../../../../testing/mocks';
import { statusStats, unit } from '../../../../../../testing/fixtures';
import { UnitStateService } from '../../state/unit-state.service';
import { UnitsComponent } from './units';

function createStateMock() {
  const units = signal<MeasurementUnitDto[]>([unit()]);
  const isLoading = signal(false);
  const isSaving = signal(false);
  const isDeleting = signal(false);
  const isLoadingDetail = signal(false);
  const selectedDetail = signal<MeasurementUnitDetail | null>(null);
  const generalError = signal<string | null>(null);
  const fieldErrors = signal<Record<string, string>>({});
  const stats = signal<StatusStatsDto | null>(statusStats());
  const operationSuccess = signal(0);
  const pageSize = signal(10);
  const totalElements = signal(1);
  const baseUnitsForType = signal<MeasurementUnitDto[]>([]);
  const isLoadingBaseUnits = signal(false);
  const relatedUnits = signal<MeasurementUnitRelatedDto[]>([]);
  const isLoadingRelated = signal(false);

  return {
    units,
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
    baseUnitsForType,
    isLoadingBaseUnits,
    relatedUnits,
    isLoadingRelated,
    isEmpty: computed(() => units().length === 0 && !isLoading()),
    loadUnits: vi.fn(),
    loadStats: vi.fn(),
    loadUnitById: vi.fn(),
    loadRelatedUnits: vi.fn(),
    loadBaseUnitsOfType: vi.fn(),
    createUnit: vi.fn(),
    updateUnit: vi.fn(),
    deleteUnit: vi.fn(),
    clearErrors: vi.fn(),
  };
}

type StateMock = ReturnType<typeof createStateMock>;

describe('UnitsComponent', () => {
  let state: StateMock;
  let routerStub: RouterQueryStub;

  async function setup(params: Params = {}) {
    routerStub = mockRouterQuery(params);
    state = createStateMock();

    await TestBed.configureTestingModule({
      imports: [UnitsComponent],
      providers: [
        { provide: UnitStateService, useValue: state },
        { provide: Router, useValue: routerStub.router },
        { provide: ActivatedRoute, useValue: routerStub.route },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(UnitsComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    return fixture;
  }

  function lastNavigationParams(): Record<string, unknown> {
    const calls = vi.mocked(routerStub.router.navigate).mock.calls;
    return (calls.at(-1)?.[1] as { queryParams: Record<string, unknown> }).queryParams;
  }

  it('carga el listado con los valores de la URL al iniciar', async () => {
    await setup({ page: '2', status: 'active', sort: 'name', dir: 'asc' });

    expect(state.loadUnits).toHaveBeenCalledWith(2, 10, true, 'name', 'asc');
  });

  it('usa los valores por defecto cuando la URL no trae parámetros', async () => {
    await setup();

    expect(state.loadUnits).toHaveBeenCalledWith(1, 10, null, 'createdAt', 'desc');
  });

  it('recarga el listado cuando cambian los query params', async () => {
    const fixture = await setup();
    state.loadUnits.mockClear();

    routerStub.setParams({ page: '4', status: 'inactive', sort: 'abbreviation', dir: 'asc' });
    fixture.detectChanges();
    await fixture.whenStable();

    expect(state.loadUnits).toHaveBeenCalledWith(4, 10, false, 'abbreviation', 'asc');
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

    fixture.componentInstance.onIsActiveFilterChange('all');
    expect(lastNavigationParams()).toEqual({ status: null, page: null });
  });

  it('navega al cambiar el orden y resetea la página', async () => {
    const fixture = await setup();

    fixture.componentInstance.onSortChange('abbreviation:asc');
    expect(lastNavigationParams()).toEqual({ sort: 'abbreviation', dir: 'asc', page: null });

    fixture.componentInstance.onSortChange('createdAt:desc');
    expect(lastNavigationParams()).toEqual({ sort: null, dir: 'desc', page: null });
  });

  it('limpia el orden desde el header cuando se desactiva', async () => {
    const fixture = await setup();

    fixture.componentInstance.onHeaderSort({ field: 'name', direction: null });

    expect(lastNavigationParams()).toEqual({ sort: null, dir: null, page: null });
  });

  it('abre la edición de una unidad base cargando detalle y derivadas', async () => {
    const fixture = await setup();
    const modal = TestBed.inject(ModalService);

    fixture.componentInstance.openEditModal(unit({ id: 'unit-7', isBaseUnit: true }));

    expect(state.loadUnitById).toHaveBeenCalledWith('unit-7');
    expect(state.loadRelatedUnits).toHaveBeenCalledWith('unit-7');
    expect(modal.isOpen()).toBe(true);
    expect(modal.title()).toBe('Editar Unidad de Medida');
    expect(fixture.componentInstance.selectedUnit()?.id).toBe('unit-7');
  });

  it('no carga derivadas al editar una unidad que no es base', async () => {
    const fixture = await setup();

    fixture.componentInstance.openEditModal(
      unit({ id: 'unit-8', isBaseUnit: false, baseUnitId: 'unit-1', conversionFactor: 12 }),
    );

    expect(state.loadUnitById).toHaveBeenCalledWith('unit-8');
    expect(state.loadRelatedUnits).not.toHaveBeenCalled();
  });

  it('carga las unidades base del tipo al cambiar el tipo sin ser base', async () => {
    const fixture = await setup();

    fixture.componentInstance.onIsBaseUnitChange(false);
    fixture.componentInstance.onTypeChange(UnitType.MASS);

    expect(state.loadBaseUnitsOfType).toHaveBeenCalledWith(UnitType.MASS);
  });

  it('muestra el estado vacío según el filtro activo', async () => {
    const fixture = await setup({ status: 'inactive' });
    state.units.set([]);

    fixture.detectChanges();
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('No hay unidades inactivas');
  });

  it('notifica el error general con un toast', async () => {
    const fixture = await setup();
    const toast = TestBed.inject(ToastService);
    const errorSpy = vi.spyOn(toast, 'error');

    state.generalError.set('No se pudieron cargar las unidades');
    fixture.detectChanges();
    await fixture.whenStable();

    expect(errorSpy).toHaveBeenCalledWith('No se pudieron cargar las unidades');
  });
});

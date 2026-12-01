import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { UnitStateService } from './unit-state.service';
import { UnitService } from '../../../../core/services/unit.service';
import { UnitType } from '../../../../core/constants/unit-type.constants';
import {
  appError,
  ok,
  pagedOk,
  statusStats,
  unit,
  unitDetail,
  unitRelated,
} from '../../../../../testing/fixtures';

describe('UnitStateService', () => {
  let state: UnitStateService;
  let unitService: {
    getAll: ReturnType<typeof vi.fn>;
    getStats: ReturnType<typeof vi.fn>;
    getBaseUnitsOfType: ReturnType<typeof vi.fn>;
    getById: ReturnType<typeof vi.fn>;
    create: ReturnType<typeof vi.fn>;
    update: ReturnType<typeof vi.fn>;
    delete: ReturnType<typeof vi.fn>;
    getRelated: ReturnType<typeof vi.fn>;
  };

  const createRequest = {
    name: 'Caja',
    abbreviation: 'cja',
    type: UnitType.QUANTITY,
    isBaseUnit: false,
  };

  beforeEach(() => {
    unitService = {
      getAll: vi.fn(),
      getStats: vi.fn(),
      getBaseUnitsOfType: vi.fn(),
      getById: vi.fn(),
      create: vi.fn(),
      update: vi.fn(),
      delete: vi.fn(),
      getRelated: vi.fn(),
    };

    TestBed.configureTestingModule({
      providers: [UnitStateService, { provide: UnitService, useValue: unitService }],
    });
    state = TestBed.inject(UnitStateService);
  });

  it('loadUnits carga items, paginación y filtro de estado', () => {
    unitService.getAll.mockReturnValue(
      of(pagedOk([unit()], { currentPage: 2, pageSize: 5, totalElements: 12, totalPages: 3 })),
    );

    state.loadUnits(2, 5, true, 'name', 'asc');

    expect(unitService.getAll).toHaveBeenCalledWith(
      2,
      5,
      true,
      undefined,
      undefined,
      'name',
      'asc',
    );
    expect(state.units()).toEqual([unit()]);
    expect(state.currentPage()).toBe(2);
    expect(state.pageSize()).toBe(5);
    expect(state.totalElements()).toBe(12);
    expect(state.totalPages()).toBe(3);
    expect(state.isActiveFilter()).toBe(true);
    expect(state.isLoading()).toBe(false);
    expect(state.isLast()).toBe(false);
  });

  it('loadUnits expone el error y deja la lista vacía', () => {
    unitService.getAll.mockReturnValue(
      throwError(() => appError({ message: 'Fallo de unidades' })),
    );

    state.loadUnits();

    expect(state.generalError()).toBe('Fallo de unidades');
    expect(state.isLoading()).toBe(false);
    expect(state.isEmpty()).toBe(true);
    expect(state.hasError()).toBe(true);
  });

  it('loadStats setea las estadísticas y las limpia si falla', () => {
    unitService.getStats.mockReturnValue(of(ok(statusStats())));
    state.loadStats();
    expect(state.stats()).toEqual(statusStats());

    unitService.getStats.mockReturnValue(throwError(() => appError()));
    state.loadStats();
    expect(state.stats()).toBeNull();
  });

  it('loadBaseUnitsOfType carga unidades base del tipo y apaga isLoadingBaseUnits', () => {
    unitService.getBaseUnitsOfType.mockReturnValue(of(pagedOk([unit()])));

    state.loadBaseUnitsOfType(UnitType.MASS);

    expect(unitService.getBaseUnitsOfType).toHaveBeenCalledWith(UnitType.MASS);
    expect(state.baseUnitsForType()).toEqual([unit()]);
    expect(state.isLoadingBaseUnits()).toBe(false);

    unitService.getBaseUnitsOfType.mockReturnValue(
      throwError(() => appError({ message: 'Fallo base' })),
    );
    state.loadBaseUnitsOfType(UnitType.MASS);

    expect(state.generalError()).toBe('Fallo base');
    expect(state.isLoadingBaseUnits()).toBe(false);
  });

  it('createUnit agrega la unidad, suma totales e incrementa operationSuccess', () => {
    unitService.create.mockReturnValue(of(ok(unit())));

    state.createUnit(createRequest);

    expect(unitService.create).toHaveBeenCalledWith(createRequest);
    expect(state.units()).toEqual([unit()]);
    expect(state.totalElements()).toBe(1);
    expect(state.operationSuccess()).toBe(1);
    expect(state.isSaving()).toBe(false);
  });

  it('createUnit asigna fieldErrors ante un 400 y no incrementa operationSuccess', () => {
    unitService.create.mockReturnValue(
      throwError(() =>
        appError({
          status: 400,
          message: 'Error de validación',
          fieldErrors: { abbreviation: 'Requerido' },
        }),
      ),
    );

    state.createUnit(createRequest);

    expect(state.fieldErrors()).toEqual({ abbreviation: 'Requerido' });
    expect(state.generalError()).toBeNull();
    expect(state.operationSuccess()).toBe(0);
    expect(state.isSaving()).toBe(false);
  });

  it('updateUnit reemplaza la unidad de la lista', () => {
    unitService.getAll.mockReturnValue(of(pagedOk([unit(), unit({ id: 'unit-2', name: 'Caja' })])));
    state.loadUnits();

    unitService.update.mockReturnValue(of(ok(unit({ id: 'unit-2', name: 'Caja grande' }))));
    state.updateUnit('unit-2', { name: 'Caja grande' });

    expect(unitService.update).toHaveBeenCalledWith('unit-2', { name: 'Caja grande' });
    expect(state.units()[1].name).toBe('Caja grande');
    expect(state.operationSuccess()).toBe(1);
    expect(state.isSaving()).toBe(false);
  });

  it('deleteUnit remueve la unidad y decrementa totalElements', () => {
    unitService.getAll.mockReturnValue(
      of(pagedOk([unit(), unit({ id: 'unit-2' })], { totalElements: 2 })),
    );
    state.loadUnits();

    unitService.delete.mockReturnValue(of(void 0));
    state.deleteUnit('unit-1');

    expect(unitService.delete).toHaveBeenCalledWith('unit-1');
    expect(state.units()).toEqual([unit({ id: 'unit-2' })]);
    expect(state.totalElements()).toBe(1);
    expect(state.operationSuccess()).toBe(1);
    expect(state.isDeleting()).toBe(false);

    unitService.delete.mockReturnValue(throwError(() => appError({ message: 'Unidad en uso' })));
    state.deleteUnit('unit-2');

    expect(state.generalError()).toBe('Unidad en uso');
    expect(state.isDeleting()).toBe(false);
  });

  it('loadUnitById consulta el detalle y reporta errores apagando isLoadingDetail', () => {
    unitService.getById.mockReturnValue(of(ok(unitDetail())));
    state.loadUnitById('unit-1');

    expect(unitService.getById).toHaveBeenCalledWith('unit-1');
    expect(state.selectedDetail()).toEqual(unitDetail());
    expect(state.isLoadingDetail()).toBe(false);

    unitService.getById.mockReturnValue(throwError(() => appError({ message: 'No encontrada' })));
    state.loadUnitById('unit-1');

    expect(state.generalError()).toBe('No encontrada');
    expect(state.isLoadingDetail()).toBe(false);
  });

  it('clearErrors limpia errores, detalle y unidades relacionadas', () => {
    unitService.getById.mockReturnValue(of(ok(unitDetail())));
    state.loadUnitById('unit-1');
    unitService.getRelated.mockReturnValue(of(ok([unitRelated()])));
    state.loadRelatedUnits('unit-1');

    state.clearErrors();

    expect(state.fieldErrors()).toEqual({});
    expect(state.generalError()).toBeNull();
    expect(state.selectedDetail()).toBeNull();
    expect(state.relatedUnits()).toEqual([]);
  });

  it('loadRelatedUnits carga las unidades relacionadas y apaga isLoadingRelated', () => {
    unitService.getRelated.mockReturnValue(of(ok([unitRelated()])));

    state.loadRelatedUnits('unit-1');

    expect(unitService.getRelated).toHaveBeenCalledWith('unit-1');
    expect(state.relatedUnits()).toEqual([unitRelated()]);
    expect(state.isLoadingRelated()).toBe(false);

    unitService.getRelated.mockReturnValue(
      throwError(() => appError({ message: 'Fallo relacionadas' })),
    );
    state.loadRelatedUnits('unit-1');

    expect(state.generalError()).toBe('Fallo relacionadas');
    expect(state.isLoadingRelated()).toBe(false);
  });
});

import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { MovementStateService } from './movement-state.service';
import { MovementService } from '../../../../core/services/movement.service';
import { appError, movement, movementSummary, ok, pagedOk } from '../../../../../testing/fixtures';

describe('MovementStateService', () => {
  let state: MovementStateService;
  let movementService: {
    getAll: ReturnType<typeof vi.fn>;
    getById: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    movementService = { getAll: vi.fn(), getById: vi.fn() };

    TestBed.configureTestingModule({
      providers: [MovementStateService, { provide: MovementService, useValue: movementService }],
    });
    state = TestBed.inject(MovementStateService);
  });

  it('loadMovements carga items, paginación y ordenamiento', () => {
    movementService.getAll.mockReturnValue(
      of(
        pagedOk([movementSummary()], {
          currentPage: 1,
          pageSize: 5,
          totalElements: 6,
          totalPages: 2,
        }),
      ),
    );

    state.loadMovements(1, 5, 'type', 'asc');

    expect(movementService.getAll).toHaveBeenCalledWith(1, 5, 'type', 'asc', '');
    expect(state.items()).toEqual([movementSummary()]);
    expect(state.currentPage()).toBe(1);
    expect(state.pageSize()).toBe(5);
    expect(state.totalElements()).toBe(6);
    expect(state.totalPages()).toBe(2);
    expect(state.isLoading()).toBe(false);
    expect(state.isEmpty()).toBe(false);
  });

  it('loadMovements expone el error y apaga isLoading', () => {
    movementService.getAll.mockReturnValue(
      throwError(() => appError({ message: 'Fallo movimientos' })),
    );

    state.loadMovements();

    expect(state.generalError()).toBe('Fallo movimientos');
    expect(state.isLoading()).toBe(false);
    expect(state.isEmpty()).toBe(true);
    expect(state.hasError()).toBe(true);
  });

  it('loadMovementById consulta el detalle y apaga isLoadingDetail', () => {
    movementService.getById.mockReturnValue(of(ok(movement())));

    state.loadMovementById('mov-1');

    expect(movementService.getById).toHaveBeenCalledWith('mov-1');
    expect(state.selectedDetail()).toEqual(movement());
    expect(state.isLoadingDetail()).toBe(false);
  });

  it('loadMovementById expone el error y apaga isLoadingDetail', () => {
    movementService.getById.mockReturnValue(
      throwError(() => appError({ message: 'No encontrado' })),
    );

    state.loadMovementById('mov-1');

    expect(state.generalError()).toBe('No encontrado');
    expect(state.isLoadingDetail()).toBe(false);
  });

  it('clearErrors limpia el error y el detalle seleccionado', () => {
    movementService.getById.mockReturnValue(of(ok(movement())));
    state.loadMovementById('mov-1');
    movementService.getAll.mockReturnValue(throwError(() => appError({ message: 'Fallo' })));
    state.loadMovements();

    state.clearErrors();

    expect(state.generalError()).toBeNull();
    expect(state.selectedDetail()).toBeNull();
    expect(state.hasError()).toBe(false);
  });

  it('isEmpty es true antes de cargar y hasError es false sin errores', () => {
    expect(state.isEmpty()).toBe(true);
    expect(state.hasError()).toBe(false);
    expect(state.isLoading()).toBe(false);
  });
});

import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import type {
  InventoryMovementDto,
  InventoryMovementSummaryDto,
} from '../../../../../core/models/responses/movement.responses';
import type { RouterQueryStub } from '../../../../../../testing/mocks';
import { mockRouterQuery } from '../../../../../../testing/mocks';
import { movement, movementSummary } from '../../../../../../testing/fixtures';
import { ModalService } from '../../../../../shared/services/modal.service';
import { ToastService } from '../../../../../shared/services/toast.service';
import { MovementStateService } from '../../state/movement-state.service';
import { MovementsComponent } from './movements';

describe('MovementsComponent', () => {
  let routeStub: RouterQueryStub;
  let state: ReturnType<typeof createStateMock>;
  let modalService: ModalService;
  let toastService: ToastService;

  function createStateMock() {
    const items = signal<InventoryMovementSummaryDto[]>([movementSummary()]);
    const isLoading = signal(false);
    const pageSize = signal(10);
    const totalElements = signal(1);
    const generalError = signal<string | null>(null);
    const selectedDetail = signal<InventoryMovementDto | null>(null);
    const isLoadingDetail = signal(false);
    const isEmpty = computed(() => items().length === 0 && !isLoading());

    return {
      items,
      isLoading,
      pageSize,
      totalElements,
      generalError,
      selectedDetail,
      isLoadingDetail,
      isEmpty,
      loadMovements: vi.fn(),
      loadMovementById: vi.fn(),
      clearErrors: vi.fn(),
    };
  }

  beforeEach(async () => {
    routeStub = mockRouterQuery({ page: '2', dir: 'asc' });
    state = createStateMock();

    await TestBed.configureTestingModule({
      imports: [MovementsComponent],
      providers: [
        { provide: MovementStateService, useValue: state },
        { provide: ActivatedRoute, useValue: routeStub.route },
        { provide: Router, useValue: routeStub.router },
      ],
    }).compileComponents();

    modalService = TestBed.inject(ModalService);
    toastService = TestBed.inject(ToastService);
  });

  function setup(): {
    fixture: ReturnType<typeof TestBed.createComponent<MovementsComponent>>;
    component: MovementsComponent;
    element: HTMLElement;
  } {
    const fixture = TestBed.createComponent(MovementsComponent);
    fixture.detectChanges();
    return {
      fixture,
      component: fixture.componentInstance,
      element: fixture.nativeElement as HTMLElement,
    };
  }

  it('carga los movimientos según la página y el orden de la URL', () => {
    const { element } = setup();

    expect(state.loadMovements).toHaveBeenCalledWith(2, 10, 'createdAt', 'asc', '');
    expect(element.textContent).toContain('Más antiguos');
    expect(element.textContent).toContain('Bodega principal');
    expect(element.textContent).toContain('BOD-01');
  });

  it('carga el listado con la búsqueda de la URL', () => {
    const fixture = TestBed.createComponent(MovementsComponent);
    fixture.detectChanges();
    routeStub.setParams({ page: '2', dir: 'asc', q: 'fac-001' });
    fixture.detectChanges();

    expect(state.loadMovements).toHaveBeenLastCalledWith(2, 10, 'createdAt', 'asc', 'fac-001');
  });

  it('guarda la búsqueda en la URL y reinicia la página', () => {
    const { component } = setup();

    component.onSearch('  fac-001  ');

    expect(routeStub.router.navigate).toHaveBeenCalledWith([], {
      relativeTo: routeStub.route,
      queryParams: { q: 'fac-001', page: null },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  });

  it('actualiza la URL al cambiar de página', () => {
    const { component } = setup();

    component.onPageChange(3);

    expect(routeStub.router.navigate).toHaveBeenCalledWith([], {
      relativeTo: routeStub.route,
      queryParams: { page: 3 },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });

    component.onPageChange(1);

    expect(routeStub.router.navigate).toHaveBeenLastCalledWith([], {
      relativeTo: routeStub.route,
      queryParams: { page: null },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  });

  it('actualiza la URL al elegir un orden distinto al de la página', () => {
    const { component } = setup();

    component.onSortChange('createdAt:desc');

    expect(routeStub.router.navigate).toHaveBeenCalledWith([], {
      relativeTo: routeStub.route,
      queryParams: { sort: null, dir: 'desc', page: null },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  });

  it('quita el orden al pulsar el encabezado sin dirección', () => {
    const { component } = setup();

    component.onHeaderSort({ field: 'createdAt', direction: null });

    expect(routeStub.router.navigate).toHaveBeenCalledWith([], {
      relativeTo: routeStub.route,
      queryParams: { sort: null, dir: null, page: null },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  });

  it('recarga el listado con la página y el orden actuales', () => {
    const { component } = setup();
    state.loadMovements.mockClear();

    component.onRefresh();

    expect(state.loadMovements).toHaveBeenCalledWith(2, 10, 'createdAt', 'asc', '');
  });

  it('carga el detalle y abre el modal al seleccionar una fila', () => {
    const { component } = setup();
    const summary = movementSummary({ id: 'mov-42' });

    component.onRowDetailClick(summary);
    expect(state.loadMovementById).toHaveBeenCalledWith('mov-42');

    state.selectedDetail.set(movement({ id: 'mov-42' }));
    state.isLoadingDetail.set(false);
    TestBed.tick();

    expect(modalService.isOpen()).toBe(true);
    expect(modalService.title()).toBe('Detalle de Movimiento');
  });

  it('muestra el estado vacío cuando no hay movimientos', () => {
    const { element } = setup();

    state.items.set([]);
    state.isLoading.set(false);
    TestBed.tick();

    expect(element.textContent).toContain('No hay movimientos registrados');
  });

  it('notifica el error de carga con un toast', () => {
    setup();

    state.generalError.set('No se pudieron cargar los movimientos');
    TestBed.tick();

    expect(toastService.toasts().at(-1)).toMatchObject({
      type: 'error',
      message: 'No se pudieron cargar los movimientos',
    });
  });
});

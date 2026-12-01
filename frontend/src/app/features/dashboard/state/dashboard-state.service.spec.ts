import { TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';
import { DashboardStateService } from './dashboard-state.service';
import { DashboardService } from '../../../core/services/dashboard.service';
import { appError, dashboardSummary, ok } from '../../../../testing/fixtures';
import type { DashboardSummaryDto } from '../../../core/models/responses/dashboard.responses';

describe('DashboardStateService', () => {
  let service: DashboardStateService;
  let dashboardService: { getSummary: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    dashboardService = { getSummary: vi.fn() };
    TestBed.configureTestingModule({
      providers: [DashboardStateService, { provide: DashboardService, useValue: dashboardService }],
    });
    service = TestBed.inject(DashboardStateService);
  });

  it('load guarda el resumen y apaga la carga', () => {
    dashboardService.getSummary.mockReturnValue(of(ok(dashboardSummary())));

    service.load();

    expect(service.summary()).toEqual(dashboardSummary());
    expect(service.isLoading()).toBe(false);
    expect(service.hasError()).toBe(false);
  });

  it('load mantiene los datos previos mientras recarga', () => {
    dashboardService.getSummary.mockReturnValue(of(ok(dashboardSummary())));
    service.load();

    const pending = new Subject<{ data: DashboardSummaryDto }>();
    dashboardService.getSummary.mockReturnValue(pending);
    service.load();

    expect(service.isLoading()).toBe(true);
    expect(service.summary()).not.toBeNull();

    pending.next(ok(dashboardSummary({ kpis: { ...dashboardSummary().kpis, movementsToday: 3 } })));
    pending.complete();

    expect(service.isLoading()).toBe(false);
    expect(service.summary()?.kpis.movementsToday).toBe(3);
  });

  it('load expone el mensaje del error normalizado', () => {
    dashboardService.getSummary.mockReturnValue(
      throwError(() => appError({ status: 500, message: 'No se pudo cargar el resumen' })),
    );

    service.load();

    expect(service.hasError()).toBe(true);
    expect(service.error()).toBe('No se pudo cargar el resumen');
    expect(service.isLoading()).toBe(false);
    expect(service.summary()).toBeNull();
  });

  it('isEmpty es true cuando el resumen llega sin movimientos recientes', () => {
    dashboardService.getSummary.mockReturnValue(of(ok(dashboardSummary({ recentMovements: [] }))));

    service.load();

    expect(service.isEmpty()).toBe(true);
  });

  it('isEmpty es false antes de cargar datos', () => {
    expect(service.isEmpty()).toBe(false);
  });
});

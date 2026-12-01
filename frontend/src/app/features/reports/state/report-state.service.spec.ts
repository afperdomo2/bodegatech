import { TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';
import { ReportStateService } from './report-state.service';
import { ReportService } from '../../../core/services/report.service';
import { appError, ok, reportSummary } from '../../../../testing/fixtures';
import type { ReportSummaryDto } from '../../../core/models/responses/report.responses';

describe('ReportStateService', () => {
  let service: ReportStateService;
  let reportService: { getSummary: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    reportService = { getSummary: vi.fn() };
    TestBed.configureTestingModule({
      providers: [ReportStateService, { provide: ReportService, useValue: reportService }],
    });
    service = TestBed.inject(ReportStateService);
  });

  it('load guarda el reporte y apaga la carga', () => {
    reportService.getSummary.mockReturnValue(of(ok(reportSummary())));

    service.load();

    expect(reportService.getSummary).toHaveBeenCalledWith(30);
    expect(service.summary()).toEqual(reportSummary());
    expect(service.isLoading()).toBe(false);
    expect(service.hasError()).toBe(false);
  });

  it('load mantiene los datos previos mientras recarga', () => {
    reportService.getSummary.mockReturnValue(of(ok(reportSummary())));
    service.load();

    const pending = new Subject<{ data: ReportSummaryDto }>();
    reportService.getSummary.mockReturnValue(pending);
    service.load(7);

    expect(reportService.getSummary).toHaveBeenLastCalledWith(7);
    expect(service.isLoading()).toBe(true);
    expect(service.summary()).not.toBeNull();

    pending.next(ok(reportSummary({ kpis: { ...reportSummary().kpis, stockoutIncidents: 1 } })));
    pending.complete();

    expect(service.isLoading()).toBe(false);
    expect(service.summary()?.kpis.stockoutIncidents).toBe(1);
  });

  it('load expone el mensaje del error normalizado', () => {
    reportService.getSummary.mockReturnValue(
      throwError(() => appError({ status: 500, message: 'No se pudo cargar el reporte' })),
    );

    service.load();

    expect(service.hasError()).toBe(true);
    expect(service.error()).toBe('No se pudo cargar el reporte');
    expect(service.isLoading()).toBe(false);
    expect(service.summary()).toBeNull();
  });

  it('isEmpty es true cuando no hay productos en el ranking', () => {
    reportService.getSummary.mockReturnValue(of(ok(reportSummary({ topProducts: [] }))));

    service.load();

    expect(service.isEmpty()).toBe(true);
  });

  it('isEmpty es false antes de cargar datos', () => {
    expect(service.isEmpty()).toBe(false);
  });
});

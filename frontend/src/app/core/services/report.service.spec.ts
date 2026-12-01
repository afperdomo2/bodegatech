import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ReportService } from './report.service';
import { ApiService } from './api';
import { ok, reportSummary } from '../../../testing/fixtures';
import { mockApiService } from '../../../testing/mocks';

describe('ReportService', () => {
  let service: ReportService;
  let api: ReturnType<typeof mockApiService>;

  beforeEach(() => {
    api = mockApiService();
    TestBed.configureTestingModule({
      providers: [ReportService, { provide: ApiService, useValue: api }],
    });
    service = TestBed.inject(ReportService);
  });

  it('getSummary consulta treinta días por defecto', () => {
    api.get.mockReturnValue(of(ok(reportSummary())));

    service.getSummary().subscribe();

    expect(api.get).toHaveBeenCalledWith('/reports/summary?days=30');
  });

  it('getSummary respeta el periodo solicitado', () => {
    api.get.mockReturnValue(of(ok(reportSummary())));

    service.getSummary(90).subscribe();

    expect(api.get).toHaveBeenCalledWith('/reports/summary?days=90');
  });
});

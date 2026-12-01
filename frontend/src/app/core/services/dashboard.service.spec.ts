import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { DashboardService } from './dashboard.service';
import { ApiService } from './api';
import { dashboardSummary, ok } from '../../../testing/fixtures';
import { mockApiService } from '../../../testing/mocks';

describe('DashboardService', () => {
  let service: DashboardService;
  let api: ReturnType<typeof mockApiService>;

  beforeEach(() => {
    api = mockApiService();
    TestBed.configureTestingModule({
      providers: [DashboardService, { provide: ApiService, useValue: api }],
    });
    service = TestBed.inject(DashboardService);
  });

  it('getSummary consulta siete días por defecto', () => {
    api.get.mockReturnValue(of(ok(dashboardSummary())));

    service.getSummary().subscribe();

    expect(api.get).toHaveBeenCalledWith('/dashboard/summary?days=7');
  });

  it('getSummary respeta los días solicitados', () => {
    api.get.mockReturnValue(of(ok(dashboardSummary())));

    service.getSummary(30).subscribe();

    expect(api.get).toHaveBeenCalledWith('/dashboard/summary?days=30');
  });
});

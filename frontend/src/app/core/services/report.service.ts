import { Injectable, inject } from '@angular/core';
import { ApiService } from './api';
import type { ApiResponse } from '../models/api.models';
import type { ReportSummaryDto } from '../models/responses/report.responses';

/** Acceso al reporte operativo agregado. */
@Injectable({ providedIn: 'root' })
export class ReportService {
  private api = inject(ApiService);

  /** GET /api/reports/summary — indicadores, serie y ranking del periodo. */
  getSummary(days = 30) {
    return this.api.get<ApiResponse<ReportSummaryDto>>(`/reports/summary?days=${days}`);
  }
}

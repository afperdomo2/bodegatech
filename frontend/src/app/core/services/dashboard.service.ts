import { Injectable, inject } from '@angular/core';
import { ApiService } from './api';
import type { ApiResponse } from '../models/api.models';
import type { DashboardSummaryDto } from '../models/responses/dashboard.responses';

/** Acceso al resumen agregado del dashboard. */
@Injectable({ providedIn: 'root' })
export class DashboardService {
  private api = inject(ApiService);

  /** GET /api/dashboard/summary — indicadores, serie diaria y actividad reciente. */
  getSummary(days = 7) {
    return this.api.get<ApiResponse<DashboardSummaryDto>>(`/dashboard/summary?days=${days}`);
  }
}

import { Injectable, computed, inject, signal } from '@angular/core';
import { DashboardService } from '../../../core/services/dashboard.service';
import type { AppError } from '../../../core/models/api.models';
import type { DashboardSummaryDto } from '../../../core/models/responses/dashboard.responses';

/** Estado del resumen del dashboard: datos, carga y error. */
@Injectable({ providedIn: 'root' })
export class DashboardStateService {
  private dashboardService = inject(DashboardService);

  private _summary = signal<DashboardSummaryDto | null>(null);
  private _isLoading = signal(false);
  private _error = signal<string | null>(null);

  readonly summary = this._summary.asReadonly();
  readonly isLoading = this._isLoading.asReadonly();
  readonly error = this._error.asReadonly();

  readonly hasError = computed(() => this._error() !== null);
  readonly isEmpty = computed(() => {
    const summary = this._summary();
    return summary !== null && summary.recentMovements.length === 0;
  });

  /**
   * Carga el resumen agregado.
   * Mantiene los datos previos mientras recarga para no vaciar la pantalla.
   *
   * @param days días de la serie de movimientos
   */
  load(days = 7): void {
    this._isLoading.set(true);
    this._error.set(null);

    this.dashboardService.getSummary(days).subscribe({
      next: (response) => {
        this._summary.set(response.data);
        this._isLoading.set(false);
      },
      error: (err: AppError) => {
        this._error.set(err.message);
        this._isLoading.set(false);
      },
    });
  }
}

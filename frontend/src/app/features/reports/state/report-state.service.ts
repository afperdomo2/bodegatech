import { Injectable, computed, inject, signal } from '@angular/core';
import { ReportService } from '../../../core/services/report.service';
import type { AppError } from '../../../core/models/api.models';
import type { ReportSummaryDto } from '../../../core/models/responses/report.responses';

/** Estado del reporte operativo: datos, carga y error. */
@Injectable({ providedIn: 'root' })
export class ReportStateService {
  private reportService = inject(ReportService);

  private _summary = signal<ReportSummaryDto | null>(null);
  private _isLoading = signal(false);
  private _error = signal<string | null>(null);

  readonly summary = this._summary.asReadonly();
  readonly isLoading = this._isLoading.asReadonly();
  readonly error = this._error.asReadonly();

  readonly hasError = computed(() => this._error() !== null);
  readonly isEmpty = computed(() => {
    const summary = this._summary();
    return summary !== null && summary.topProducts.length === 0;
  });

  /**
   * Carga el reporte del periodo indicado.
   * Mantiene los datos previos mientras recarga para no vaciar la pantalla.
   *
   * @param days tamaño del periodo en días
   */
  load(days = 30): void {
    this._isLoading.set(true);
    this._error.set(null);

    this.reportService.getSummary(days).subscribe({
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

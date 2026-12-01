/** Dirección de la tendencia de un producto frente al periodo anterior. */
export type ReportTrend = 'UP' | 'DOWN' | 'FLAT';

/** Indicadores del reporte operativo. */
export interface ReportKpisDto {
  exitVolume: number;
  exitVolumeTrendPct: number;
  /** Salidas del periodo divididas entre el stock total actual. */
  turnover: number;
  stockoutIncidents: number;
  stockoutIncidentsTrendPct: number;
}

/** Punto de la serie temporal (día o semana según el rango). */
export interface ReportSeriesPointDto {
  periodStart: string;
  entries: number;
  exits: number;
}

/** Producto con mayor volumen de salidas en el periodo. */
export interface TopProductDto {
  sku: string;
  name: string;
  units: number;
  trend: ReportTrend;
}

/** Resumen del reporte operativo. */
export interface ReportSummaryDto {
  kpis: ReportKpisDto;
  series: ReportSeriesPointDto[];
  topProducts: TopProductDto[];
}

import type { MovementType } from '../../constants/movement-type.constants';

/** Indicadores del resumen del dashboard. */
export interface DashboardKpisDto {
  inventoryValue: number;
  lowStockCount: number;
  criticalStockCount: number;
  activeWarehouses: number;
  inactiveWarehouses: number;
  movementsToday: number;
  /** Variación porcentual frente a ayer; 0 cuando no hubo movimientos. */
  movementsTrendPct: number;
}

/** Unidades movidas en un día (ISO `yyyy-MM-dd`). */
export interface DailyMovementDto {
  date: string;
  entries: number;
  exits: number;
}

/** Movimiento reciente mostrado en la actividad del dashboard. */
export interface RecentMovementDto {
  id: string;
  type: MovementType;
  warehouseName: string;
  units: number;
  itemCount: number;
  occurredAt: string;
}

/** Resumen agregado del dashboard. */
export interface DashboardSummaryDto {
  kpis: DashboardKpisDto;
  movementSeries: DailyMovementDto[];
  recentMovements: RecentMovementDto[];
}

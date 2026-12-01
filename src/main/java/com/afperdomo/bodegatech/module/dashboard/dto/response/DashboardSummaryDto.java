package com.afperdomo.bodegatech.module.dashboard.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Resumen completo del dashboard: indicadores, serie diaria y actividad reciente.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Resumen agregado del dashboard")
public class DashboardSummaryDto {

    @Schema(description = "Indicadores principales")
    private DashboardKpisDto kpis;

    @Schema(description = "Unidades movidas por día, del más antiguo al más reciente")
    private List<DailyMovementDto> movementSeries;

    @Schema(description = "Últimos movimientos registrados, del más reciente al más antiguo")
    private List<RecentMovementDto> recentMovements;
}

package com.afperdomo.bodegatech.module.report.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Punto de la serie temporal del reporte. El backend agrupa por día o semana
 * según el rango solicitado.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Unidades de entrada y salida de un periodo")
public class ReportSeriesPointDto {

    @Schema(description = "Inicio del día o de la semana representada", example = "2026-12-01")
    private LocalDate periodStart;

    @Schema(description = "Unidades que sumaron stock", example = "120")
    private BigDecimal entries;

    @Schema(description = "Unidades que restaron stock", example = "85")
    private BigDecimal exits;
}

package com.afperdomo.bodegatech.module.dashboard.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Unidades que entraron y salieron en un día de la serie del dashboard.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Movimientos agregados de un día")
public class DailyMovementDto {

    @Schema(description = "Día al que corresponden las cifras", example = "2026-12-01")
    private LocalDate date;

    @Schema(description = "Unidades que sumaron stock", example = "120")
    private BigDecimal entries;

    @Schema(description = "Unidades que restaron stock", example = "85")
    private BigDecimal exits;
}

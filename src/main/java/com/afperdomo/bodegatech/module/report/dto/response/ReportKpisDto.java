package com.afperdomo.bodegatech.module.report.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Indicadores del reporte para el periodo solicitado.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Indicadores del reporte operativo")
public class ReportKpisDto {

    @Schema(description = "Unidades que salieron del inventario en el periodo", example = "24592")
    private BigDecimal exitVolume;

    @Schema(description = "Variación del volumen de salidas frente al periodo anterior", example = "12.5")
    private double exitVolumeTrendPct;

    @Schema(description = "Salidas del periodo divididas entre el stock total actual", example = "4.80")
    private BigDecimal turnover;

    @Schema(description = "Productos distintos que quedaron sin stock en algún movimiento del periodo",
            example = "12")
    private long stockoutIncidents;

    @Schema(description = "Variación de rupturas frente al periodo anterior", example = "-14.3")
    private double stockoutIncidentsTrendPct;
}

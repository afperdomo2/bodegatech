package com.afperdomo.bodegatech.module.report.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Reporte operativo: indicadores, serie temporal y ranking de productos.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Resumen del reporte operativo")
public class ReportSummaryDto {

    @Schema(description = "Indicadores del periodo")
    private ReportKpisDto kpis;

    @Schema(description = "Serie temporal, del periodo más antiguo al más reciente")
    private List<ReportSeriesPointDto> series;

    @Schema(description = "Cinco productos con más unidades de salida")
    private List<TopProductDto> topProducts;
}

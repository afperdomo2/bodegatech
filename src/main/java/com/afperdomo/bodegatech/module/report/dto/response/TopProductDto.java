package com.afperdomo.bodegatech.module.report.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Producto con mayor volumen de salidas en el periodo.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Producto con mayor salida en el periodo")
public class TopProductDto {

    @Schema(description = "SKU del producto", example = "PS-400-001")
    private String sku;

    @Schema(description = "Nombre del producto", example = "Panel Solar 400W")
    private String name;

    @Schema(description = "Unidades que salieron en el periodo", example = "1250")
    private BigDecimal units;

    @Schema(description = "Tendencia frente al periodo anterior: UP, DOWN o FLAT", example = "UP")
    private TrendDirection trend;
}

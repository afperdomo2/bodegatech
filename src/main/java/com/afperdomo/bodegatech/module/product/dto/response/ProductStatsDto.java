package com.afperdomo.bodegatech.module.product.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Conteo de productos por estado para los filtros del listado.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Conteo de productos por estado")
public class ProductStatsDto {

    @Schema(description = "Total de productos", example = "24")
    private long total;

    @Schema(description = "Productos activos", example = "20")
    private long active;

    @Schema(description = "Productos inactivos", example = "4")
    private long inactive;
}

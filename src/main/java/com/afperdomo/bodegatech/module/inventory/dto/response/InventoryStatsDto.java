package com.afperdomo.bodegatech.module.inventory.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Conteos del inventario para los filtros del listado.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Conteo de registros de inventario")
public class InventoryStatsDto {

    @Schema(description = "Total de registros", example = "120")
    private long total;

    @Schema(description = "Registros con stock bajo", example = "8")
    private long lowStock;
}

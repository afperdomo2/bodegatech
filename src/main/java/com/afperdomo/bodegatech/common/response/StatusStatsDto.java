package com.afperdomo.bodegatech.common.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Conteo de registros por estado (total, activos e inactivos).
 * Se usa en los endpoints de estadísticas de los listados.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Conteo de registros por estado")
public class StatusStatsDto {

    @Schema(description = "Total de registros", example = "24")
    private long total;

    @Schema(description = "Registros activos", example = "20")
    private long active;

    @Schema(description = "Registros inactivos", example = "4")
    private long inactive;
}

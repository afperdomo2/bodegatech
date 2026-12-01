package com.afperdomo.bodegatech.module.dashboard.dto.response;

import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Movimiento reciente mostrado en el panel de actividad del dashboard.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Movimiento reciente del inventario")
public class RecentMovementDto {

    @Schema(description = "ID del movimiento")
    private UUID id;

    @Schema(description = "Tipo de movimiento", example = "PURCHASE_ENTRY")
    private MovementType type;

    @Schema(description = "Bodega donde se registró", example = "Bodega Central")
    private String warehouseName;

    @Schema(description = "Unidades totales movidas", example = "50")
    private BigDecimal units;

    @Schema(description = "Cantidad de líneas del movimiento", example = "1")
    private long itemCount;

    @Schema(description = "Fecha y hora del registro")
    private LocalDateTime occurredAt;
}

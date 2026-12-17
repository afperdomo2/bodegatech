package com.afperdomo.bodegatech.module.dashboard.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Indicadores del dashboard calculados en una sola consulta agregada.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Indicadores del resumen del dashboard")
public class DashboardKpisDto {

    @Schema(description = "Valor del inventario a costo: suma de cantidad por costo unitario (se omite para OPERADOR)", example = "1245000.00")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal inventoryValue;

    @Schema(description = "Registros de inventario con cantidad menor o igual al mínimo del producto", example = "14")
    private long lowStockCount;

    @Schema(description = "Registros de inventario sin existencias (cantidad menor o igual a cero)", example = "2")
    private long criticalStockCount;

    @Schema(description = "Bodegas activas", example = "3")
    private long activeWarehouses;

    @Schema(description = "Bodegas inactivas", example = "2")
    private long inactiveWarehouses;

    @Schema(description = "Movimientos registrados hoy", example = "27")
    private long movementsToday;

    @Schema(description = "Variación porcentual de movimientos frente a ayer", example = "8.0")
    private double movementsTrendPct;
}

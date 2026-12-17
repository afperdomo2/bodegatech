package com.afperdomo.bodegatech.module.product.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * DTO para actualizar parcialmente un producto existente.
 * Utilizado en solicitudes PATCH /products/{id}.
 *
 * <p>Todos los campos son opcionales: solo los campos presentes en el cuerpo de la
 * solicitud serán modificados. Los campos ausentes (null) se ignoran y conservan
 * su valor actual en la base de datos.
 *
 * <p>El SKU es inmutable y no puede modificarse después de la creación.
 * 
 * <p>Stock es de lectura solamente y no puede ser editado vía CRUD — se gestiona
 * únicamente a través de Movimientos de Inventario.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Solicitud para actualizar parcialmente un producto existente. Solo los campos enviados se modifican.")
public class UpdateProductRequest {

    @Size(min = 1, max = 255, message = "El nombre debe tener entre 1 y 255 caracteres si se proporciona")
    @Schema(description = "Nombre del producto (opcional)", example = "Laptop Dell Pro", nullable = true)
    private String name;

    @Size(max = 2000, message = "La descripción no puede superar los 2000 caracteres")
    @Schema(description = "Descripción del producto (opcional)", example = "Laptop de 15 pulgadas con procesador Intel i9", nullable = true)
    private String description;

    @Positive(message = "El precio de venta debe ser mayor a 0")
    @Digits(integer = 15, fraction = 4, message = "El precio de venta admite máximo 15 enteros y 4 decimales")
    @Schema(description = "Precio de venta del producto (opcional)", example = "1800.0000", nullable = true)
    private BigDecimal salePrice;

    @Min(value = 0, message = "El costo no puede ser negativo")
    @Digits(integer = 15, fraction = 4, message = "El costo admite máximo 15 enteros y 4 decimales")
    @Schema(description = "Costo del producto (opcional)", example = "900.0000", nullable = true)
    private BigDecimal costPrice;

    @Min(value = 0, message = "Stock mínimo no puede ser negativo")
    @Digits(integer = 15, fraction = 4, message = "El stock mínimo admite máximo 15 enteros y 4 decimales")
    @Schema(description = "Stock mínimo recomendado (opcional)", example = "15.0000", nullable = true)
    private BigDecimal minStock;

    @Min(value = 0, message = "Stock máximo no puede ser negativo")
    @Digits(integer = 15, fraction = 4, message = "El stock máximo admite máximo 15 enteros y 4 decimales")
    @Schema(description = "Stock máximo permitido (opcional)", example = "600.0000", nullable = true)
    private BigDecimal maxStock;

    @Schema(description = "ID de la categoría del producto (opcional)", example = "123e4567-e89b-12d3-a456-426614174000", nullable = true)
    private UUID categoryId;

    @Schema(description = "ID de la unidad de medida base (opcional)", example = "550e8400-e29b-41d4-a716-446655440000", nullable = true)
    private UUID unitId;

    @Schema(description = "ID del proveedor principal (opcional)", example = "550e8400-e29b-41d4-a716-446655440001", nullable = true)
    private UUID supplierId;

    @Size(max = 100, message = "El código de barras no puede superar los 100 caracteres")
    @Schema(description = "Código de barras (opcional, máx 100 caracteres)", example = "7501234567890", nullable = true)
    private String barcode;

    @Schema(description = "Estado activo del producto (opcional)", example = "true", nullable = true)
    private Boolean isActive;
}

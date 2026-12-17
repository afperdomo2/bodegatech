package com.afperdomo.bodegatech.module.category.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO para crear una nueva categoría.
 * Utilizado en solicitudes POST /categories.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Solicitud para crear una nueva categoría")
public class CreateCategoryRequest {

    @NotBlank(message = "El nombre de la categoría es obligatorio")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
    @Schema(description = "Nombre de la categoría", example = "Electrónica")
    private String name;

    @Size(max = 1000, message = "La descripción no puede superar los 1000 caracteres")
    @Schema(description = "Descripción de la categoría (opcional)", example = "Productos electrónicos y computadoras")
    private String description;
}

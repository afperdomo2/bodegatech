package com.afperdomo.bodegatech.module.warehouse.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Solicitud para crear una nueva bodega")
public class CreateWarehouseRequest {

    @NotBlank(message = "El nombre de la bodega es obligatorio")
    @Size(max = 255, message = "El nombre de la bodega no puede superar los 255 caracteres")
    @Schema(description = "Nombre de la bodega", example = "Bodega Principal Norte")
    private String name;

    @NotBlank(message = "El código de la bodega es obligatorio")
    @Size(max = 50, message = "El código no puede superar los 50 caracteres")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$",
            message = "El código solo admite letras, números, guion y guion bajo")
    @Schema(description = "Código único de la bodega", example = "BDG-001")
    private String code;

    @Size(max = 255, message = "La ubicación no puede superar los 255 caracteres")
    @Schema(description = "Ubicación física (opcional)", example = "Planta 1, Ala Norte, Puerta 3", nullable = true)
    private String location;

    @NotBlank(message = "La descripción es obligatoria")
    @Size(max = 1000, message = "La descripción no puede superar los 1000 caracteres")
    @Schema(description = "Descripción de la bodega", example = "Bodega principal para almacenamiento de productos secos y no perecederos")
    private String description;
}

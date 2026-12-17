package com.afperdomo.bodegatech.module.supplier.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Solicitud para actualizar parcialmente un proveedor. Solo los campos enviados se modifican.")
public class UpdateSupplierRequest {

    @Size(max = 255, message = "El nombre del proveedor no puede superar los 255 caracteres")
    @Schema(description = "Nombre del proveedor (opcional)", example = "Distribuidora Alimentos del Valle S.A.S", nullable = true)
    private String name;

    @Size(max = 50, message = "El NIT no puede superar los 50 caracteres")
    @Schema(description = "NIT del proveedor (sin dígito verificador) (opcional)", example = "900123456-7", nullable = true)
    private String nit;

    @Size(max = 255, message = "El nombre del contacto no puede superar los 255 caracteres")
    @Schema(description = "Nombre del contacto principal (opcional)", example = "Carlos Andrés Morales", nullable = true)
    private String contactName;

    @Email(message = "El email debe ser válido")
    @Size(max = 255, message = "El email no puede superar los 255 caracteres")
    @Schema(description = "Email de contacto (opcional)", example = "cmorales@distvalles.com", nullable = true)
    private String email;

    @Size(max = 30, message = "El teléfono no puede superar los 30 caracteres")
    @Schema(description = "Teléfono de contacto (opcional)", example = "+57 312 456 7890", nullable = true)
    private String phone;

    @Size(max = 500, message = "La dirección no puede superar los 500 caracteres")
    @Schema(description = "Dirección física del proveedor (opcional)", example = "Cra 15 #80-45, Bogotá, Colombia", nullable = true)
    private String address;

    @Schema(description = "Estado activo del proveedor (opcional)", example = "true", nullable = true)
    private Boolean isActive;
}

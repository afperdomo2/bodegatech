package com.afperdomo.bodegatech.module.supplier.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Solicitud para crear un nuevo proveedor")
public class CreateSupplierRequest {

    @NotBlank(message = "El nombre del proveedor es obligatorio")
    @Size(max = 255, message = "El nombre del proveedor no puede superar los 255 caracteres")
    @Schema(description = "Nombre del proveedor", example = "Distribuidora Alimentos del Valle S.A.S")
    private String name;

    @NotBlank(message = "El NIT es obligatorio")
    @Size(max = 50, message = "El NIT no puede superar los 50 caracteres")
    @Schema(description = "NIT del proveedor (sin dígito verificador)", example = "900123456-7")
    private String nit;

    @NotBlank(message = "El nombre del contacto es obligatorio")
    @Size(max = 255, message = "El nombre del contacto no puede superar los 255 caracteres")
    @Schema(description = "Nombre del contacto principal", example = "Carlos Andrés Morales")
    private String contactName;

    @NotBlank(message = "El email es obligatorio")
    @Email(message = "El email debe ser válido")
    @Size(max = 255, message = "El email no puede superar los 255 caracteres")
    @Schema(description = "Email de contacto", example = "cmorales@distvalles.com")
    private String email;

    @NotBlank(message = "El teléfono es obligatorio")
    @Size(max = 30, message = "El teléfono no puede superar los 30 caracteres")
    @Schema(description = "Teléfono de contacto", example = "+57 312 456 7890")
    private String phone;

    @NotBlank(message = "La dirección es obligatoria")
    @Size(max = 500, message = "La dirección no puede superar los 500 caracteres")
    @Schema(description = "Dirección física del proveedor", example = "Cra 15 #80-45, Bogotá, Colombia")
    private String address;
}

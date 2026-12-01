package com.afperdomo.bodegatech.module.auth.dto.request;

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
@Schema(description = "Credenciales para iniciar sesión")
public class LoginRequest {

    @NotBlank(message = "El email es obligatorio")
    @Email(message = "El email no tiene un formato válido")
    @Size(max = 150, message = "El email no puede superar los 150 caracteres")
    @Schema(description = "Email de la cuenta", example = "admin@bodegatech.local")
    private String email;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(max = 72, message = "La contraseña no puede superar los 72 caracteres")
    @Schema(description = "Contraseña de la cuenta", example = "MiClaveSegura123!")
    private String password;

    @Schema(
            description = "Mantiene la sesión iniciada en este dispositivo usando un token persistente",
            example = "true")
    @Builder.Default
    private Boolean rememberMe = false;
}

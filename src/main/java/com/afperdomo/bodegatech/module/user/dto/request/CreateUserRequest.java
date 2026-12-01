package com.afperdomo.bodegatech.module.user.dto.request;

import com.afperdomo.bodegatech.module.user.enums.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Datos para crear un usuario")
public class CreateUserRequest {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
    @Schema(description = "Nombre visible", example = "Ana Pérez")
    private String name;

    @NotBlank(message = "El email es obligatorio")
    @Email(message = "El email no tiene un formato válido")
    @Size(max = 150, message = "El email no puede superar los 150 caracteres")
    @Schema(description = "Email único", example = "ana@bodegatech.local")
    private String email;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
    @Schema(description = "Contraseña inicial", example = "MiClaveSegura123!")
    private String password;

    @NotEmpty(message = "El usuario debe tener al menos un rol")
    @Schema(description = "Roles asignados", example = "[\"OPERADOR\"]")
    private Set<UserRole> roles;

    @Builder.Default
    @Schema(description = "Indica si la cuenta nace activa", example = "true")
    private Boolean isActive = true;
}

package com.afperdomo.bodegatech.module.user.dto.request;

import com.afperdomo.bodegatech.module.user.enums.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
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
@Schema(description = "Datos para actualizar un usuario. Solo se modifican los campos enviados.")
public class UpdateUserRequest {

    @Size(min = 1, max = 100, message = "El nombre debe tener entre 1 y 100 caracteres")
    @Schema(description = "Nombre visible", example = "Ana Pérez", nullable = true)
    private String name;

    @Email(message = "El email no tiene un formato válido")
    @Size(min = 1, max = 150, message = "El email debe tener entre 1 y 150 caracteres")
    @Schema(description = "Email único", example = "ana@bodegatech.local", nullable = true)
    private String email;

    @Size(min = 1, message = "El usuario debe tener al menos un rol")
    @Schema(description = "Roles asignados", example = "[\"OPERADOR\"]", nullable = true)
    private Set<UserRole> roles;

    @Schema(description = "Estado de la cuenta", example = "true", nullable = true)
    private Boolean isActive;
}

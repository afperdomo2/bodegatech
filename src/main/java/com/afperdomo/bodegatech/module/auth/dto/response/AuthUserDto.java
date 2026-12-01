package com.afperdomo.bodegatech.module.auth.dto.response;

import com.afperdomo.bodegatech.module.user.enums.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Datos públicos del usuario autenticado")
public class AuthUserDto {

    @Schema(description = "ID único del usuario", example = "123e4567-e89b-12d3-a456-426614174000")
    private UUID id;

    @Schema(description = "Nombre visible", example = "Ana Pérez")
    private String name;

    @Schema(description = "Email de la cuenta", example = "ana@bodegatech.local")
    private String email;

    @Schema(description = "Roles del usuario", example = "[\"OPERADOR\"]")
    private Set<UserRole> roles;

    @Schema(description = "Indica si la cuenta está activa", example = "true")
    private Boolean isActive;

    @Schema(description = "Último inicio de sesión correcto", example = "2026-11-30T10:15:00")
    private LocalDateTime lastLoginAt;

    @Schema(description = "Fecha de creación de la cuenta", example = "2026-11-30T10:15:00")
    private LocalDateTime createdAt;
}

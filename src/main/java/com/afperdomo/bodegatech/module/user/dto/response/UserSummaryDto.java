package com.afperdomo.bodegatech.module.user.dto.response;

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
@Schema(description = "Resumen de un usuario para listados")
public class UserSummaryDto {

    private UUID id;
    private String name;
    private String email;
    private Set<UserRole> roles;
    private Boolean isActive;
    private LocalDateTime lastLoginAt;
    private LocalDateTime createdAt;
    private LocalDateTime deletedAt;
}

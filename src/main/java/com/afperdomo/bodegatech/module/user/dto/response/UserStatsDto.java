package com.afperdomo.bodegatech.module.user.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Conteos de usuarios por estado")
public class UserStatsDto {

    private long total;
    private long active;
    private long inactive;
    private long deleted;
}

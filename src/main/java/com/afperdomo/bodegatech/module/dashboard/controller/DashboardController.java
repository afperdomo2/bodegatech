package com.afperdomo.bodegatech.module.dashboard.controller;

import com.afperdomo.bodegatech.common.exception.InvalidRequestException;
import com.afperdomo.bodegatech.common.response.ApiResponse;
import com.afperdomo.bodegatech.config.openapi.ApiAccess;
import com.afperdomo.bodegatech.module.dashboard.dto.response.DashboardSummaryDto;
import com.afperdomo.bodegatech.module.dashboard.service.DashboardService;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Resumen agregado de inventario, movimientos y bodegas para el dashboard.
 */
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
@SecurityRequirement(name = "sessionAuth")
@Tag(name = "Dashboard", description = "Resumen agregado del sistema de inventario")
public class DashboardController {

    private static final int MIN_DAYS = 1;
    private static final int MAX_DAYS = 90;

    private final DashboardService dashboardService;

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Resumen del dashboard",
            description = "Devuelve los indicadores principales, la serie diaria de unidades movidas y la actividad reciente. El valor del inventario se omite para OPERADOR.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "Resumen obtenido exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500",
                    description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<DashboardSummaryDto>> getSummary(
            @Parameter(description = "Días de la serie de movimientos (1 a 90; por defecto 7)")
            @RequestParam(name = "days", defaultValue = "7") int days) {

        if (days < MIN_DAYS || days > MAX_DAYS) {
            throw new InvalidRequestException("days",
                    "El parámetro 'days' debe estar entre " + MIN_DAYS + " y " + MAX_DAYS);
        }
        return ResponseEntity.ok(ApiResponse.success(
                "Resumen obtenido exitosamente", dashboardService.getSummary(days)));
    }
}

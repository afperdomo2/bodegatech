package com.afperdomo.bodegatech.module.report.controller;

import com.afperdomo.bodegatech.common.exception.InvalidRequestException;
import com.afperdomo.bodegatech.common.response.ApiResponse;
import com.afperdomo.bodegatech.config.openapi.ApiAccess;
import com.afperdomo.bodegatech.module.report.dto.response.ReportSummaryDto;
import com.afperdomo.bodegatech.module.report.service.ReportService;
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
 * Reporte operativo agregado de inventario y movimientos.
 */
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@SecurityRequirement(name = "sessionAuth")
@Tag(name = "Reportes", description = "Reporte operativo de inventario y movimientos")
public class ReportController {

    private static final int MIN_DAYS = 1;
    private static final int MAX_DAYS = 365;

    private final ReportService reportService;

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.CONSULTOR})
    @Operation(summary = "Resumen del reporte",
            description = "Devuelve indicadores, serie temporal y productos con mayor salida para el periodo.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "Reporte obtenido exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500",
                    description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<ReportSummaryDto>> getSummary(
            @Parameter(description = "Días del periodo (1 a 365; por defecto 30)")
            @RequestParam(name = "days", defaultValue = "30") int days) {

        if (days < MIN_DAYS || days > MAX_DAYS) {
            throw new InvalidRequestException("days",
                    "El parámetro 'days' debe estar entre " + MIN_DAYS + " y " + MAX_DAYS);
        }
        return ResponseEntity.ok(ApiResponse.success(
                "Reporte obtenido exitosamente", reportService.getSummary(days)));
    }
}

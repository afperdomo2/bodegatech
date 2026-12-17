package com.afperdomo.bodegatech.module.unit.controller;

import com.afperdomo.bodegatech.common.response.ApiResponse;
import com.afperdomo.bodegatech.common.response.PagedResponse;
import com.afperdomo.bodegatech.common.response.StatusStatsDto;
import com.afperdomo.bodegatech.common.util.Pagination;
import com.afperdomo.bodegatech.common.util.Sorting;
import com.afperdomo.bodegatech.config.openapi.ApiAccess;
import com.afperdomo.bodegatech.module.unit.dto.request.CreateMeasurementUnitRequest;
import com.afperdomo.bodegatech.module.unit.dto.request.UpdateMeasurementUnitRequest;
import com.afperdomo.bodegatech.module.unit.dto.response.MeasurementUnitDto;
import com.afperdomo.bodegatech.module.unit.dto.response.MeasurementUnitDetail;
import com.afperdomo.bodegatech.module.unit.dto.response.MeasurementUnitRelatedDto;
import com.afperdomo.bodegatech.module.unit.dto.response.MeasurementUnitSummaryDto;
import com.afperdomo.bodegatech.module.unit.enums.UnitType;
import com.afperdomo.bodegatech.module.unit.service.MeasurementUnitService;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/units")
@RequiredArgsConstructor
@SecurityRequirement(name = "sessionAuth")
@Tag(name = "Unidades de Medida", description = "API para la gestión de unidades de medida")
public class MeasurementUnitController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("name", "abbreviation", "type", "createdAt");

    private final MeasurementUnitService unitService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Listar todas las unidades de medida", description = "Obtiene una lista de unidades de medida con filtros opcionales por estado (activas/inactivas), isBase y/o type")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de unidades obtenida exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<PagedResponse<MeasurementUnitSummaryDto>>> getAllUnits(
            @Parameter(description = "Número de página (comenzando en 1)")
            @RequestParam(name = "page", defaultValue = "1") int page,
            @Parameter(description = "Cantidad de elementos por página")
            @RequestParam(name = "size", defaultValue = "10") int size,
            @Parameter(description = "Campo para ordenar: name, abbreviation, type o createdAt (createdAt por defecto)")
            @RequestParam(name = "sortBy", defaultValue = "createdAt") String sortBy,
            @Parameter(description = "Dirección del ordenamiento (ASC o DESC)")
            @RequestParam(name = "direction", defaultValue = "DESC") Sort.Direction direction,
            @Parameter(description = "Filtro por estado (true=activos, false=inactivos, null=todos)")
            @RequestParam(name = "isActive", required = false) Boolean isActive,
            @Parameter(description = "Filtro opcional: si es true, solo retorna unidades base")
            @RequestParam(name = "isBase", required = false) Boolean isBase,
            @Parameter(description = "Filtro opcional por tipo de unidad (MASS, VOLUME, LENGTH, etc.)")
            @RequestParam(name = "type", required = false) UnitType type) {

        Pageable pageable = Pagination.toPageable(page, size, Sorting.resolve(direction, sortBy, ALLOWED_SORT_FIELDS));
        Page<MeasurementUnitSummaryDto> units = unitService.findAllUnits(pageable, isActive, isBase, type);
        PagedResponse<MeasurementUnitSummaryDto> pagedResponse = new PagedResponse<>(units);

        return ResponseEntity.ok(ApiResponse.success("Unidades de medida obtenidas exitosamente", pagedResponse));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Estadísticas de unidades", description = "Devuelve el total y los conteos por estado.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Estadísticas obtenidas exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<StatusStatsDto>> getUnitStats() {
        return ResponseEntity.ok(ApiResponse.success("Estadísticas obtenidas exitosamente", unitService.getStats()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Obtener unidad de medida por ID", description = "Obtiene los detalles completos de una unidad de medida")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Unidad encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Unidad no encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<MeasurementUnitDetail>> getUnitById(
            @Parameter(description = "ID único de la unidad")
            @PathVariable("id") UUID id) {

        MeasurementUnitDetail unit = unitService.findUnitById(id);
        return ResponseEntity.ok(ApiResponse.success("Unidad de medida obtenida exitosamente", unit));
    }

    @GetMapping("/{id}/related")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Obtener unidades derivadas de una unidad base", description = "Obtiene la lista de unidades derivadas (activas) relacionadas a una unidad base, ordenadas por factor de conversión ascendente")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de unidades derivadas (puede estar vacía)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Unidad no encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "La unidad no es una unidad base"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<List<MeasurementUnitRelatedDto>>> getRelatedUnits(
            @Parameter(description = "ID único de la unidad base")
            @PathVariable("id") UUID id) {

        List<MeasurementUnitRelatedDto> relatedUnits = unitService.findRelatedUnits(id);
        return ResponseEntity.ok(ApiResponse.success("Unidades derivadas obtenidas exitosamente", relatedUnits));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ApiAccess(roles = UserRole.ADMIN)
    @Operation(summary = "Crear nueva unidad de medida", description = "Crea una nueva unidad de medida")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Unidad creada exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Conflicto — nombre o abreviación duplicados"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<MeasurementUnitDto>> createUnit(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos de la unidad a crear", required = true)
            @Valid @RequestBody CreateMeasurementUnitRequest request) {

        MeasurementUnitDto unit = unitService.createUnit(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Unidad de medida creada exitosamente", unit));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ApiAccess(roles = UserRole.ADMIN)
    @Operation(summary = "Actualizar unidad de medida parcialmente", description = "Actualiza los campos indicados de una unidad de medida existente")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Unidad actualizada exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Unidad no encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Conflicto — nombre o abreviación duplicados"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<MeasurementUnitDto>> updateUnit(
            @Parameter(description = "ID único de la unidad a actualizar")
            @PathVariable("id") UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Campos a actualizar (solo los campos enviados serán modificados)", required = true)
            @Valid @RequestBody UpdateMeasurementUnitRequest request) {

        MeasurementUnitDto unit = unitService.updateUnit(id, request);
        return ResponseEntity.ok(ApiResponse.success("Unidad de medida actualizada exitosamente", unit));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ApiAccess(roles = UserRole.ADMIN)
    @Operation(summary = "Desactivar unidad de medida", description = "Desactiva una unidad de medida (soft delete, no se elimina de la base de datos)")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Unidad desactivada exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Unidad no encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Conflicto — unidad tiene factores de conversión asociados"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<Void> deleteUnit(
            @Parameter(description = "ID único de la unidad a desactivar")
            @PathVariable("id") UUID id) {

        unitService.deleteUnit(id);
        return ResponseEntity.noContent().build();
    }
}

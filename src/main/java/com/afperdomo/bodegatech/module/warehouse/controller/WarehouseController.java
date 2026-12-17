package com.afperdomo.bodegatech.module.warehouse.controller;

import com.afperdomo.bodegatech.common.response.ApiResponse;
import com.afperdomo.bodegatech.common.response.PagedResponse;
import com.afperdomo.bodegatech.common.response.StatusStatsDto;
import com.afperdomo.bodegatech.common.util.Pagination;
import com.afperdomo.bodegatech.common.util.Sorting;
import com.afperdomo.bodegatech.config.openapi.ApiAccess;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.warehouse.dto.request.CreateWarehouseRequest;
import com.afperdomo.bodegatech.module.warehouse.dto.request.UpdateWarehouseRequest;
import com.afperdomo.bodegatech.module.warehouse.dto.response.WarehouseDto;
import com.afperdomo.bodegatech.module.warehouse.service.WarehouseService;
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
import org.springframework.web.bind.annotation.*;

import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/warehouses")
@RequiredArgsConstructor
@SecurityRequirement(name = "sessionAuth")
@Tag(name = "Bodegas", description = "Gestión de bodegas")
public class WarehouseController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("name", "code", "createdAt");

    private final WarehouseService warehouseService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Listar todas las bodegas", description = "Obtiene una lista de bodegas con filtro opcional por estado (activas/inactivas).")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de bodegas obtenida exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<PagedResponse<WarehouseDto>>> listWarehouses(
            @Parameter(description = "Número de página (comenzando en 1)")
            @RequestParam(name = "page", defaultValue = "1") int page,
            @Parameter(description = "Cantidad de elementos por página")
            @RequestParam(name = "size", defaultValue = "10") int size,
            @Parameter(description = "Campo para ordenar: name, code o createdAt (createdAt por defecto)")
            @RequestParam(name = "sortBy", defaultValue = "createdAt") String sortBy,
            @Parameter(description = "Dirección del ordenamiento (ASC o DESC)")
            @RequestParam(name = "direction", defaultValue = "DESC") Sort.Direction direction,
            @Parameter(description = "Filtro por estado (true=activos, false=inactivos, null=todos)")
            @RequestParam(name = "isActive", required = false) Boolean isActive) {

        Pageable pageable = Pagination.toPageable(page, size, Sorting.resolve(direction, sortBy, ALLOWED_SORT_FIELDS));
        Page<WarehouseDto> result = warehouseService.findAllWarehouses(pageable, isActive);
        PagedResponse<WarehouseDto> pagedResponse = new PagedResponse<>(result);
        return ResponseEntity.ok(ApiResponse.success("Bodegas obtenidas exitosamente", pagedResponse));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Estadísticas de bodegas", description = "Devuelve el total y los conteos por estado.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Estadísticas obtenidas exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<StatusStatsDto>> getWarehouseStats() {
        return ResponseEntity.ok(ApiResponse.success("Estadísticas obtenidas exitosamente", warehouseService.getStats()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Obtener bodega por ID", description = "Obtiene los detalles de una bodega específica")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Bodega encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega no encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<WarehouseDto>> getWarehouse(
            @Parameter(description = "ID único de la bodega")
            @PathVariable("id") UUID id) {
        WarehouseDto result = warehouseService.findWarehouseById(id);
        return ResponseEntity.ok(ApiResponse.success("Bodega obtenida exitosamente", result));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ApiAccess(roles = UserRole.ADMIN)
    @Operation(summary = "Crear nueva bodega", description = "Crea una nueva bodega")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Bodega creada exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Código de bodega ya registrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<WarehouseDto>> createWarehouse(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos de la bodega a crear", required = true)
            @Valid @RequestBody CreateWarehouseRequest request) {
        WarehouseDto result = warehouseService.createWarehouse(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Bodega creada exitosamente", result));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ApiAccess(roles = UserRole.ADMIN)
    @Operation(summary = "Actualizar bodega parcialmente", description = "Actualiza los campos indicados de una bodega existente.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Bodega actualizada exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega no encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "Código de bodega ya registrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<WarehouseDto>> updateWarehouse(
            @Parameter(description = "ID único de la bodega")
            @PathVariable("id") UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos a actualizar", required = true)
            @Valid @RequestBody UpdateWarehouseRequest request) {
        WarehouseDto result = warehouseService.updateWarehouse(id, request);
        return ResponseEntity.ok(ApiResponse.success("Bodega actualizada exitosamente", result));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ApiAccess(roles = UserRole.ADMIN)
    @Operation(summary = "Eliminar bodega", description = "Elimina una bodega existente")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Bodega eliminada exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega no encontrada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<Void> deleteWarehouse(
            @Parameter(description = "ID único de la bodega")
            @PathVariable("id") UUID id) {
        warehouseService.deleteWarehouse(id);
        return ResponseEntity.noContent().build();
    }
}

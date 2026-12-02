package com.afperdomo.bodegatech.module.supplier.controller;

import com.afperdomo.bodegatech.common.response.ApiResponse;
import com.afperdomo.bodegatech.common.response.PagedResponse;
import com.afperdomo.bodegatech.common.response.StatusStatsDto;
import com.afperdomo.bodegatech.common.util.Pagination;
import com.afperdomo.bodegatech.common.util.Sorting;
import com.afperdomo.bodegatech.config.openapi.ApiAccess;
import com.afperdomo.bodegatech.module.supplier.dto.request.CreateSupplierRequest;
import com.afperdomo.bodegatech.module.supplier.dto.request.UpdateSupplierRequest;
import com.afperdomo.bodegatech.module.supplier.dto.response.SupplierDto;
import com.afperdomo.bodegatech.module.supplier.service.SupplierService;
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
import org.springframework.web.bind.annotation.*;

import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/suppliers")
@RequiredArgsConstructor
@SecurityRequirement(name = "sessionAuth")
@Tag(name = "Proveedores", description = "Gestión de proveedores")
public class SupplierController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("name", "nit", "createdAt");

    private final SupplierService supplierService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Listar todos los proveedores", description = "Obtiene una lista de proveedores con filtro opcional por estado (activos/inactivos).")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de proveedores obtenida exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<PagedResponse<SupplierDto>>> listSuppliers(
            @Parameter(description = "Número de página (comenzando en 1)")
            @RequestParam(name = "page", defaultValue = "1") int page,
            @Parameter(description = "Cantidad de elementos por página")
            @RequestParam(name = "size", defaultValue = "10") int size,
            @Parameter(description = "Campo para ordenar: name, nit o createdAt (createdAt por defecto)")
            @RequestParam(name = "sortBy", defaultValue = "createdAt") String sortBy,
            @Parameter(description = "Dirección del ordenamiento (ASC o DESC)")
            @RequestParam(name = "direction", defaultValue = "DESC") Sort.Direction direction,
            @Parameter(description = "Filtro por estado (true=activos, false=inactivos, null=todos)")
            @RequestParam(name = "isActive", required = false) Boolean isActive) {

        Pageable pageable = Pagination.toPageable(page, size, Sorting.resolve(direction, sortBy, ALLOWED_SORT_FIELDS));
        Page<SupplierDto> result = supplierService.findAllSuppliers(pageable, isActive);
        PagedResponse<SupplierDto> pagedResponse = new PagedResponse<>(result);
        return ResponseEntity.ok(ApiResponse.success("Proveedores obtenidos exitosamente", pagedResponse));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Estadísticas de proveedores", description = "Devuelve el total y los conteos por estado.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Estadísticas obtenidas exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<StatusStatsDto>> getSupplierStats() {
        return ResponseEntity.ok(ApiResponse.success("Estadísticas obtenidas exitosamente", supplierService.getStats()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Obtener proveedor por ID", description = "Obtiene los detalles de un proveedor específico")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Proveedor encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Proveedor no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<SupplierDto>> getSupplier(
            @Parameter(description = "ID único del proveedor")
            @PathVariable("id") UUID id) {
        SupplierDto result = supplierService.findSupplierById(id);
        return ResponseEntity.ok(ApiResponse.success("Proveedor obtenido exitosamente", result));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR})
    @Operation(summary = "Crear nuevo proveedor", description = "Crea un nuevo proveedor")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Proveedor creado exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "NIT ya registrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<SupplierDto>> createSupplier(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos del proveedor a crear", required = true)
            @Valid @RequestBody CreateSupplierRequest request) {
        SupplierDto result = supplierService.createSupplier(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Proveedor creado exitosamente", result));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR})
    @Operation(summary = "Actualizar proveedor parcialmente", description = "Actualiza los campos indicados de un proveedor existente.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Proveedor actualizado exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Proveedor no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422", description = "NIT ya registrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<SupplierDto>> updateSupplier(
            @Parameter(description = "ID único del proveedor")
            @PathVariable("id") UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos a actualizar", required = true)
            @Valid @RequestBody UpdateSupplierRequest request) {
        SupplierDto result = supplierService.updateSupplier(id, request);
        return ResponseEntity.ok(ApiResponse.success("Proveedor actualizado exitosamente", result));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ApiAccess(roles = UserRole.ADMIN)
    @Operation(summary = "Eliminar proveedor", description = "Elimina un proveedor existente")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Proveedor eliminado exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Proveedor no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<Void> deleteSupplier(
            @Parameter(description = "ID único del proveedor")
            @PathVariable("id") UUID id) {
        supplierService.deleteSupplier(id);
        return ResponseEntity.noContent().build();
    }
}

package com.afperdomo.bodegatech.module.inventorymovement.controller;

import com.afperdomo.bodegatech.module.inventorymovement.dto.request.AddMovementDetailsRequest;
import com.afperdomo.bodegatech.module.inventorymovement.dto.request.CreateMovementRequest;
import com.afperdomo.bodegatech.module.inventorymovement.dto.response.InventoryMovementDto;
import com.afperdomo.bodegatech.module.inventorymovement.dto.response.InventoryMovementSummaryDto;
import com.afperdomo.bodegatech.module.inventorymovement.service.InventoryMovementService;
import com.afperdomo.bodegatech.common.idempotency.IdempotencyKeys;
import com.afperdomo.bodegatech.common.response.ApiResponse;
import com.afperdomo.bodegatech.common.response.PagedResponse;
import com.afperdomo.bodegatech.common.util.Pagination;
import com.afperdomo.bodegatech.common.util.Sorting;
import com.afperdomo.bodegatech.config.openapi.ApiAccess;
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
@RequestMapping("/api/movements")
@RequiredArgsConstructor
@SecurityRequirement(name = "sessionAuth")
@Tag(name = "Movimientos de Inventario", description = "Gestión de movimientos de inventario")
public class InventoryMovementController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("createdAt", "type");

    private final InventoryMovementService movementService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Listar movimientos", description = "Obtiene una lista paginada de movimientos de inventario")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Movimientos obtenidos exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<PagedResponse<InventoryMovementSummaryDto>>> listMovements(
            @Parameter(description = "Número de página (comenzando en 1)")
            @RequestParam(name = "page", defaultValue = "1") int page,
            @Parameter(description = "Cantidad de elementos por página")
            @RequestParam(name = "size", defaultValue = "10") int size,
            @Parameter(description = "Campo para ordenar: createdAt o type (createdAt por defecto)")
            @RequestParam(name = "sortBy", defaultValue = "createdAt") String sortBy,
            @Parameter(description = "Dirección del ordenamiento (ASC o DESC)")
            @RequestParam(name = "direction", defaultValue = "DESC") Sort.Direction direction,
            @Parameter(description = "Búsqueda libre por documento de referencia, observaciones, bodega o proveedor")
            @RequestParam(name = "q", required = false) String search) {

        Pageable pageable = Pagination.toPageable(page, size, Sorting.resolve(direction, sortBy, ALLOWED_SORT_FIELDS));
        Page<InventoryMovementSummaryDto> result = movementService.findAll(pageable, search);
        PagedResponse<InventoryMovementSummaryDto> pagedResponse = new PagedResponse<>(result);
        return ResponseEntity.ok(ApiResponse.success("Movimientos obtenidos exitosamente", pagedResponse));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Obtener movimiento por ID", description = "Obtiene los detalles completos de un movimiento de inventario")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Movimiento encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Movimiento no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<InventoryMovementDto>> getMovement(
            @Parameter(description = "ID único del movimiento")
            @PathVariable("id") UUID id) {
        InventoryMovementDto result = movementService.findById(id);
        return ResponseEntity.ok(ApiResponse.success("Movimiento obtenido exitosamente", result));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR})
    @Operation(summary = "Crear movimiento", description = "Crea un nuevo movimiento de inventario con sus detalles y actualiza el stock en inventory. Requiere la cabecera `Idempotency-Key`: reintentar con la misma clave y el mismo cuerpo devuelve el movimiento ya creado sin volver a mover stock. OPERADOR solo puede registrar entradas, salidas y traslados; los ajustes quedan para ADMIN y SUPERVISOR.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Movimiento creado exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos o cabecera Idempotency-Key ausente o mal formada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bodega, producto o proveedor no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Stock insuficiente, clave reutilizada con otro cuerpo u operación idéntica en curso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<InventoryMovementDto>> createMovement(
            @Parameter(description = "Clave de idempotencia: 1-64 caracteres [A-Za-z0-9._-]. Reintentar con la misma clave y cuerpo no duplica el movimiento", required = true, example = "3f1a2b4c-5d6e-4f70-8a91-b2c3d4e5f607")
            @RequestHeader(name = IdempotencyKeys.HEADER, required = false) String idempotencyKey,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos del movimiento a crear", required = true)
            @Valid @RequestBody CreateMovementRequest request) {
        IdempotencyKeys.requireValid(idempotencyKey);
        InventoryMovementDto result = movementService.createMovement(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Movimiento de inventario creado exitosamente", result));
    }

    @PostMapping("/{id}/details")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR})
    @Operation(summary = "Agregar detalles a movimiento existente", description = "Agrega nuevos detalles a un movimiento ya existente y actualiza el stock en inventory")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Detalles agregados exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Movimiento o producto no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Stock insuficiente para el movimiento"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<InventoryMovementDto>> addDetails(
            @Parameter(description = "ID único del movimiento")
            @PathVariable("id") UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Detalles a agregar", required = true)
            @Valid @RequestBody AddMovementDetailsRequest request) {
        InventoryMovementDto result = movementService.addDetails(id, request);
        return ResponseEntity.ok(ApiResponse.success("Detalles agregados exitosamente al movimiento", result));
    }
}
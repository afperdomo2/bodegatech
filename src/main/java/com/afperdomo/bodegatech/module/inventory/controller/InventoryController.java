package com.afperdomo.bodegatech.module.inventory.controller;

import com.afperdomo.bodegatech.module.inventory.dto.response.InventoryDto;
import com.afperdomo.bodegatech.module.inventory.dto.response.InventorySummaryDto;
import com.afperdomo.bodegatech.module.inventory.dto.response.InventoryStatsDto;
import com.afperdomo.bodegatech.module.inventory.service.InventoryService;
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
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/inventories")
@RequiredArgsConstructor
@SecurityRequirement(name = "sessionAuth")
@Tag(name = "Inventario", description = "Gestión de inventario por producto-bodega")
public class InventoryController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("createdAt", "quantity", "lastMovementAt");

    private final InventoryService inventoryService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Listar inventario", description = "Obtiene una lista paginada de registros de inventario con filtros opcionales por bodega, producto y stock bajo")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Inventario obtenido exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<PagedResponse<InventorySummaryDto>>> listInventories(
            @Parameter(description = "Número de página (comenzando en 1)")
            @RequestParam(name = "page", defaultValue = "1") int page,
            @Parameter(description = "Cantidad de elementos por página")
            @RequestParam(name = "size", defaultValue = "10") int size,
            @Parameter(description = "Campo para ordenar: createdAt, quantity o lastMovementAt (createdAt por defecto)")
            @RequestParam(name = "sortBy", defaultValue = "createdAt") String sortBy,
            @Parameter(description = "Dirección del ordenamiento (ASC o DESC)")
            @RequestParam(name = "direction", defaultValue = "DESC") Sort.Direction direction,
            @Parameter(description = "Filtrar por ID de bodega")
            @RequestParam(name = "warehouseId", required = false) UUID warehouseId,
            @Parameter(description = "Filtrar por ID de producto")
            @RequestParam(name = "productId", required = false) UUID productId,
            @Parameter(description = "Filtrar registros con stock bajo (quantity <= product.minStock)")
            @RequestParam(name = "lowStock", required = false) Boolean lowStock,
            @Parameter(description = "Búsqueda libre por nombre, SKU o código de barras del producto")
            @RequestParam(name = "q", required = false) String search) {

        Pageable pageable = Pagination.toPageable(page, size, Sorting.resolve(direction, sortBy, ALLOWED_SORT_FIELDS));
        Page<InventorySummaryDto> result = inventoryService.findAll(pageable, warehouseId, productId, lowStock, search);
        PagedResponse<InventorySummaryDto> pagedResponse = new PagedResponse<>(result);
        return ResponseEntity.ok(ApiResponse.success("Inventario obtenido exitosamente", pagedResponse));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Estadísticas de inventario", description = "Devuelve el total de registros y los que tienen stock bajo.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Estadísticas obtenidas exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<InventoryStatsDto>> getInventoryStats(
            @Parameter(description = "Filtrar por ID de bodega")
            @RequestParam(name = "warehouseId", required = false) UUID warehouseId) {
        return ResponseEntity.ok(ApiResponse.success("Estadísticas obtenidas exitosamente", inventoryService.getStats(warehouseId)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Obtener inventario por ID", description = "Obtiene los detalles completos de un registro de inventario. El costo se omite para OPERADOR.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Inventario encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Inventario no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<InventoryDto>> getInventory(
            @Parameter(description = "ID único del registro de inventario")
            @PathVariable("id") UUID id) {
        InventoryDto result = inventoryService.findById(id);
        return ResponseEntity.ok(ApiResponse.success("Inventario obtenido exitosamente", result));
    }
}
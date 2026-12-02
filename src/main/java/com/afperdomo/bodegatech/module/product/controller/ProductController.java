package com.afperdomo.bodegatech.module.product.controller;

import com.afperdomo.bodegatech.module.product.dto.request.CreateProductRequest;
import com.afperdomo.bodegatech.module.product.dto.request.UpdateProductRequest;
import com.afperdomo.bodegatech.module.product.dto.response.ProductDto;
import com.afperdomo.bodegatech.module.product.dto.response.ProductSummaryDto;
import com.afperdomo.bodegatech.module.product.dto.response.ProductDetail;
import com.afperdomo.bodegatech.module.product.service.ProductService;
import com.afperdomo.bodegatech.common.response.ApiResponse;
import com.afperdomo.bodegatech.common.response.PagedResponse;
import com.afperdomo.bodegatech.common.response.StatusStatsDto;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@SecurityRequirement(name = "sessionAuth")
@Tag(name = "Productos", description = "API para la gestión de productos de la bodega")
public class ProductController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("name", "salePrice", "createdAt");

    private final ProductService productService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation( summary = "Listar todos los productos", description = "Obtiene una lista de productos con filtros opcionales por estado (activos/inactivos) y búsqueda por texto en nombre, SKU o código de barras." )
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Lista de productos obtenida exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<PagedResponse<ProductSummaryDto>>> getAllProducts(
            @Parameter(description = "Número de página (comenzando en 1)")
            @RequestParam(name = "page", defaultValue = "1") int page,
            @Parameter(description = "Cantidad de elementos por página")
            @RequestParam(name = "size", defaultValue = "10") int size,
            @Parameter(description = "Campo para ordenar: name, salePrice o createdAt (createdAt por defecto)")
            @RequestParam(name = "sortBy", defaultValue = "createdAt") String sortBy,
            @Parameter(description = "Dirección del ordenamiento (ASC o DESC)")
            @RequestParam(name = "direction", defaultValue = "DESC") Sort.Direction direction,
            @Parameter(description = "Filtro por estado (true=activos, false=inactivos, null=todos)")
            @RequestParam(name = "isActive", required = false) Boolean isActive,
            @Parameter(description = "Búsqueda libre por nombre, SKU o código de barras")
            @RequestParam(name = "q", required = false) String search) {

        Pageable pageable = Pagination.toPageable(page, size, Sorting.resolve(direction, sortBy, ALLOWED_SORT_FIELDS));
        Page<ProductSummaryDto> products = productService.findAllProducts(pageable, isActive, search);
        PagedResponse<ProductSummaryDto> pagedResponse = new PagedResponse<>(products);

        return ResponseEntity.ok(ApiResponse.success("Productos obtenidos exitosamente", pagedResponse));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Estadísticas de productos", description = "Devuelve el total de productos y los conteos por estado.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Estadísticas obtenidas exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<StatusStatsDto>> getProductStats() {
        return ResponseEntity.ok(ApiResponse.success("Estadísticas obtenidas exitosamente", productService.getStats()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR','OPERADOR','CONSULTOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
    @Operation(summary = "Obtener producto con detalles", description = "Obtiene los detalles completos de un producto. El costo se omite para OPERADOR.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Producto encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Producto no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<ProductDetail>> getProductById(
            @Parameter(description = "ID único del producto")
            @PathVariable("id") UUID id) {

        ProductDetail product = productService.findProductById(id);
        return ResponseEntity.ok(ApiResponse.success("Producto obtenido exitosamente", product));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR})
    @Operation(summary = "Crear nuevo producto", description = "Crea un nuevo producto sin imágenes. Las imágenes se agregan posteriormente usando los endpoints de gestión de imágenes.")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Producto creado exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Conflicto — SKU duplicado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<ProductDto>> createProduct(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos del producto a crear", required = true)
            @Valid @RequestBody CreateProductRequest request) {

        ProductDto product = productService.createProduct(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Producto creado exitosamente", product));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPERVISOR')")
    @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR})
    @Operation( summary = "Actualizar producto parcialmente", description = "Actualiza los campos indicados de un producto existente." )
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Producto actualizado exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Producto no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Conflicto de concurrencia — el registro fue modificado por otro proceso"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<ApiResponse<ProductDto>> updateProduct(
            @Parameter(description = "ID único del producto a actualizar")
            @PathVariable("id") UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Campos a actualizar (solo los campos enviados serán modificados)", required = true)
            @Valid @RequestBody UpdateProductRequest request) {

        ProductDto product = productService.updateProduct(id, request);
        return ResponseEntity.ok(ApiResponse.success("Producto actualizado exitosamente", product));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ApiAccess(roles = UserRole.ADMIN)
    @Operation(summary = "Eliminar producto", description = "Elimina permanentemente un producto, sus imágenes en S3 y registros en la base de datos (hard delete)")
    @ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Producto eliminado exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Producto no encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    public ResponseEntity<Void> deleteProduct(
            @Parameter(description = "ID único del producto a eliminar")
            @PathVariable("id") UUID id) {

        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }
}

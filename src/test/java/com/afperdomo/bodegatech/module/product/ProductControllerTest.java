package com.afperdomo.bodegatech.module.product;

import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.common.response.ApiResponse;
import com.afperdomo.bodegatech.common.response.PagedResponse;
import com.afperdomo.bodegatech.module.product.controller.ProductController;
import com.afperdomo.bodegatech.module.product.dto.request.CreateProductRequest;
import com.afperdomo.bodegatech.module.product.dto.request.UpdateProductRequest;
import com.afperdomo.bodegatech.module.product.dto.response.ProductDetail;
import com.afperdomo.bodegatech.module.product.dto.response.ProductDto;
import com.afperdomo.bodegatech.common.response.StatusStatsDto;
import com.afperdomo.bodegatech.module.product.dto.response.ProductSummaryDto;
import com.afperdomo.bodegatech.module.product.service.ProductService;
import com.afperdomo.bodegatech.module.supplier.dto.response.SupplierSummaryDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios del controlador ProductController.
 * Verifica el mapeo HTTP ↔ ApiResponse/PagedResponse y la delegación al servicio.
 */
@ExtendWith(MockitoExtension.class)
class ProductControllerTest {

    @Mock
    private ProductService productService;

    @InjectMocks
    private ProductController productController;

    private UUID productId;
    private UUID categoryId;
    private UUID unitId;
    private UUID supplierId;

    private ProductSummaryDto summaryDto;
    private ProductDto productDto;
    private ProductDetail productDetail;
    private CreateProductRequest createRequest;
    private UpdateProductRequest updateRequest;

    @BeforeEach
    void setUp() {
        productId = UUID.randomUUID();
        categoryId = UUID.randomUUID();
        unitId = UUID.randomUUID();
        supplierId = UUID.randomUUID();

        SupplierSummaryDto supplier = SupplierSummaryDto.builder()
                .id(supplierId)
                .name("Proveedor ABC")
                .nit("123456789")
                .build();

        summaryDto = ProductSummaryDto.builder()
                .id(productId)
                .name("Laptop Dell")
                .description("Laptop de 15 pulgadas")
                .salePrice(new BigDecimal("1500.00"))
                .sku("LAP-ELE-4F2A")
                .categoryId(categoryId)
                .categoryName("Electrónica")
                .unitId(unitId)
                .unitName("Unidad")
                .unitAbbreviation("und")
                .isActive(true)
                .createdAt(LocalDateTime.now())
                .build();

        productDto = ProductDto.builder()
                .id(productId)
                .name("Laptop Dell")
                .description("Laptop de 15 pulgadas")
                .salePrice(new BigDecimal("1500.00"))
                .minStock(new BigDecimal("10.00"))
                .maxStock(new BigDecimal("500.00"))
                .sku("LAP-ELE-4F2A")
                .categoryId(categoryId)
                .categoryName("Electrónica")
                .unitId(unitId)
                .unitName("Unidad")
                .unitAbbreviation("und")
                .supplier(supplier)
                .barcode("7501234567890")
                .isActive(true)
                .createdAt(LocalDateTime.now())
                .build();

        productDetail = ProductDetail.builder()
                .id(productId)
                .name("Laptop Dell")
                .description("Laptop de 15 pulgadas")
                .salePrice(new BigDecimal("1500.00"))
                .costPrice(new BigDecimal("800.00"))
                .minStock(new BigDecimal("10.00"))
                .maxStock(new BigDecimal("500.00"))
                .sku("LAP-ELE-4F2A")
                .categoryId(categoryId)
                .categoryName("Electrónica")
                .unitId(unitId)
                .unitName("Unidad")
                .unitAbbreviation("und")
                .supplier(supplier)
                .barcode("7501234567890")
                .isActive(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .version(0L)
                .images(List.of())
                .build();

        createRequest = CreateProductRequest.builder()
                .name("Laptop Dell")
                .description("Laptop de 15 pulgadas")
                .salePrice(new BigDecimal("1500.00"))
                .costPrice(new BigDecimal("800.00"))
                .minStock(new BigDecimal("10.00"))
                .maxStock(new BigDecimal("500.00"))
                .categoryId(categoryId)
                .unitId(unitId)
                .supplierId(supplierId)
                .barcode("7501234567890")
                .build();

        updateRequest = UpdateProductRequest.builder()
                .name("Laptop Dell Pro")
                .salePrice(new BigDecimal("1800.00"))
                .build();
    }

    @Test
    void getAllProductsReturnsPagedResponse() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<ProductSummaryDto> page = new PageImpl<>(List.of(summaryDto), pageable, 1);
        when(productService.findAllProducts(any(Pageable.class), any(), any())).thenReturn(page);

        ResponseEntity<ApiResponse<PagedResponse<ProductSummaryDto>>> response =
                productController.getAllProducts(1, 10, "createdAt", Sort.Direction.DESC, true, null);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals(1, response.getBody().getData().getItems().size());
        assertEquals(1, response.getBody().getData().getTotalElements());
        assertEquals(1, response.getBody().getData().getCurrentPage());
        verify(productService).findAllProducts(any(Pageable.class), any(), any());
    }

    @Test
    void getAllProductsPassesNullWhenNoStatusFilter() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<ProductSummaryDto> page = new PageImpl<>(List.of(summaryDto), pageable, 1);
        when(productService.findAllProducts(any(Pageable.class), isNull(), isNull())).thenReturn(page);

        ResponseEntity<ApiResponse<PagedResponse<ProductSummaryDto>>> response =
                productController.getAllProducts(1, 10, "createdAt", Sort.Direction.DESC, null, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(productService).findAllProducts(any(Pageable.class), isNull(), isNull());
    }

    @Test
    void getAllProductsFallsBackToCreatedAtWhenSortFieldIsNotAllowed() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "createdAt"));
        Page<ProductSummaryDto> page = new PageImpl<>(List.of(summaryDto), pageable, 1);
        when(productService.findAllProducts(any(Pageable.class), isNull(), isNull())).thenReturn(page);

        productController.getAllProducts(1, 10, "dropTable", Sort.Direction.ASC, null, null);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(productService).findAllProducts(pageableCaptor.capture(), isNull(), isNull());
        assertEquals(Sort.by(Sort.Direction.ASC, "createdAt"), pageableCaptor.getValue().getSort());
    }

    @Test
    void getAllProductsAddsCreatedAtTiebreakerForAllowedSortField() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "name"));
        Page<ProductSummaryDto> page = new PageImpl<>(List.of(summaryDto), pageable, 1);
        when(productService.findAllProducts(any(Pageable.class), isNull(), isNull())).thenReturn(page);

        productController.getAllProducts(1, 10, "name", Sort.Direction.ASC, null, null);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(productService).findAllProducts(pageableCaptor.capture(), isNull(), isNull());
        assertEquals(
                Sort.by(Sort.Direction.ASC, "name").and(Sort.by(Sort.Direction.DESC, "createdAt")),
                pageableCaptor.getValue().getSort());
    }

    @Test
    void getProductStatsReturnsCounts() {
        StatusStatsDto stats = StatusStatsDto.builder()
                .total(24L)
                .active(20L)
                .inactive(4L)
                .build();
        when(productService.getStats()).thenReturn(stats);

        ResponseEntity<ApiResponse<StatusStatsDto>> response = productController.getProductStats();

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals(24L, response.getBody().getData().getTotal());
        assertEquals(20L, response.getBody().getData().getActive());
        assertEquals(4L, response.getBody().getData().getInactive());
        verify(productService).getStats();
    }

    @Test
    void getProductByIdReturnsDetail() {
        when(productService.findProductById(productId)).thenReturn(productDetail);

        ResponseEntity<ApiResponse<ProductDetail>> response = productController.getProductById(productId);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("Laptop Dell", response.getBody().getData().getName());
        assertEquals(unitId, response.getBody().getData().getUnitId());
        verify(productService).findProductById(productId);
    }

    @Test
    void getProductByIdNotFoundPropagatesException() {
        UUID nonExistentId = UUID.randomUUID();
        when(productService.findProductById(nonExistentId))
                .thenThrow(new ResourceNotFoundException("Producto", nonExistentId));

        assertThrows(ResourceNotFoundException.class, () -> productController.getProductById(nonExistentId));
        verify(productService).findProductById(nonExistentId);
    }

    @Test
    void createProductReturnsCreated() {
        when(productService.createProduct(any(CreateProductRequest.class))).thenReturn(productDto);

        ResponseEntity<ApiResponse<ProductDto>> response = productController.createProduct(createRequest);

        assertNotNull(response);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals(productId, response.getBody().getData().getId());
        assertEquals("LAP-ELE-4F2A", response.getBody().getData().getSku());
        verify(productService).createProduct(createRequest);
    }

    @Test
    void createProductWithoutCategoryPropagatesException() {
        when(productService.createProduct(any(CreateProductRequest.class)))
                .thenThrow(new ResourceNotFoundException("Categoría", categoryId));

        assertThrows(ResourceNotFoundException.class, () -> productController.createProduct(createRequest));
        verify(productService).createProduct(createRequest);
    }

    @Test
    void updateProductReturnsUpdatedProduct() {
        when(productService.updateProduct(productId, updateRequest)).thenReturn(productDto);

        ResponseEntity<ApiResponse<ProductDto>> response = productController.updateProduct(productId, updateRequest);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("Laptop Dell", response.getBody().getData().getName());
        verify(productService).updateProduct(productId, updateRequest);
    }

    @Test
    void updateProductNotFoundPropagatesException() {
        UUID nonExistentId = UUID.randomUUID();
        when(productService.updateProduct(nonExistentId, updateRequest))
                .thenThrow(new ResourceNotFoundException("Producto", nonExistentId));

        assertThrows(ResourceNotFoundException.class,
                () -> productController.updateProduct(nonExistentId, updateRequest));
        verify(productService).updateProduct(nonExistentId, updateRequest);
    }

    @Test
    void deleteProductReturnsNoContent() {
        ResponseEntity<Void> response = productController.deleteProduct(productId);

        assertNotNull(response);
        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        verify(productService).deleteProduct(productId);
    }

    @Test
    void deleteProductNotFoundPropagatesException() {
        UUID nonExistentId = UUID.randomUUID();
        org.mockito.Mockito.doThrow(new ResourceNotFoundException("Producto", nonExistentId))
                .when(productService).deleteProduct(nonExistentId);

        assertThrows(ResourceNotFoundException.class, () -> productController.deleteProduct(nonExistentId));
        verify(productService).deleteProduct(nonExistentId);
    }
}

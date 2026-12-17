package com.afperdomo.bodegatech.module.product;

import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.common.exception.InvalidRequestException;
import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.common.security.CurrentUserAuthorities;
import com.afperdomo.bodegatech.common.util.SkuGenerator;
import com.afperdomo.bodegatech.module.category.entity.Category;
import com.afperdomo.bodegatech.module.category.repository.CategoryRepository;
import com.afperdomo.bodegatech.module.product.dto.request.CreateProductRequest;
import com.afperdomo.bodegatech.module.product.dto.request.UpdateProductRequest;
import com.afperdomo.bodegatech.module.product.dto.response.ProductDetail;
import com.afperdomo.bodegatech.module.product.dto.response.ProductDto;
import com.afperdomo.bodegatech.module.product.dto.response.ProductSummaryDto;
import com.afperdomo.bodegatech.common.response.StatusStatsDto;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.product.mapper.ProductMapper;
import com.afperdomo.bodegatech.module.product.repository.ProductRepository;
import com.afperdomo.bodegatech.module.product.service.ProductImageService;
import com.afperdomo.bodegatech.module.product.service.ProductService;
import com.afperdomo.bodegatech.module.supplier.entity.Supplier;
import com.afperdomo.bodegatech.module.supplier.repository.SupplierRepository;
import com.afperdomo.bodegatech.module.unit.entity.MeasurementUnit;
import com.afperdomo.bodegatech.module.unit.enums.UnitType;
import com.afperdomo.bodegatech.module.unit.repository.MeasurementUnitRepository;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.support.SecurityTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios del servicio ProductService.
 * Cubre listado con filtro de estado, detalle, creación con validaciones,
 * actualización parcial (incluida la regeneración de SKU) y eliminación.
 */
@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductMapper productMapper;

    @Mock
    private SkuGenerator skuGenerator;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private MeasurementUnitRepository measurementUnitRepository;

    @Mock
    private SupplierRepository supplierRepository;

    @Mock
    private ProductImageService productImageService;

    @Spy
    private CurrentUserAuthorities currentUserAuthorities = new CurrentUserAuthorities();

    @InjectMocks
    private ProductService productService;

    private UUID productId;
    private UUID categoryId;
    private UUID unitId;
    private UUID supplierId;

    private Category category;
    private MeasurementUnit unit;
    private Supplier supplier;
    private Product product;

    private ProductDto productDto;
    private ProductSummaryDto summaryDto;
    private ProductDetail productDetail;
    private CreateProductRequest createRequest;
    private UpdateProductRequest updateRequest;

    @BeforeEach
    void setUp() {
        SecurityTestSupport.authenticate(UserRole.ADMIN);
        productId = UUID.randomUUID();
        categoryId = UUID.randomUUID();
        unitId = UUID.randomUUID();
        supplierId = UUID.randomUUID();

        category = Category.builder()
                .name("Electrónica")
                .description("Productos electrónicos")
                .isActive(true)
                .build();
        category.setId(categoryId);

        unit = MeasurementUnit.builder()
                .name("Unidad")
                .abbreviation("und")
                .type(UnitType.QUANTITY)
                .isActive(true)
                .isBaseUnit(true)
                .build();
        unit.setId(unitId);

        supplier = Supplier.builder()
                .name("Proveedor ABC")
                .nit("123456789")
                .contactName("Ana Pérez")
                .email("ana@proveedor.com")
                .phone("3001234567")
                .address("Calle 1 # 2-3")
                .isActive(true)
                .build();
        supplier.setId(supplierId);

        product = Product.builder()
                .name("Laptop Dell")
                .description("Laptop de 15 pulgadas")
                .salePrice(new BigDecimal("1500.00"))
                .costPrice(new BigDecimal("800.00"))
                .minStock(new BigDecimal("10.00"))
                .maxStock(new BigDecimal("500.00"))
                .sku("LAP-ELE-4F2A")
                .category(category)
                .unit(unit)
                .supplier(supplier)
                .barcode("7501234567890")
                .isActive(true)
                .build();
        product.setId(productId);

        summaryDto = ProductSummaryDto.builder()
                .id(productId)
                .name("Laptop Dell")
                .salePrice(new BigDecimal("1500.00"))
                .sku("LAP-ELE-4F2A")
                .categoryId(categoryId)
                .categoryName("Electrónica")
                .unitId(unitId)
                .isActive(true)
                .build();

        productDto = ProductDto.builder()
                .id(productId)
                .name("Laptop Dell")
                .salePrice(new BigDecimal("1500.00"))
                .sku("LAP-ELE-4F2A")
                .categoryId(categoryId)
                .unitId(unitId)
                .isActive(true)
                .build();

        productDetail = ProductDetail.builder()
                .id(productId)
                .name("Laptop Dell")
                .salePrice(new BigDecimal("1500.00"))
                .costPrice(new BigDecimal("800.00"))
                .sku("LAP-ELE-4F2A")
                .categoryId(categoryId)
                .unitId(unitId)
                .isActive(true)
                .images(List.of())
                .version(0L)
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
                .build();

        updateRequest = UpdateProductRequest.builder()
                .name("Laptop Dell Pro")
                .salePrice(new BigDecimal("1800.00"))
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityTestSupport.clear();
    }

    // -------------------------------------------------------------------------
    // Listado
    // -------------------------------------------------------------------------

    @Test
    void findAllProductsUsesSpecificationWithStatusAndSearch() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Product> page = new PageImpl<>(List.of(product), pageable, 1);
        when(productRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(productMapper.toSummaryDto(product)).thenReturn(summaryDto);

        Page<ProductSummaryDto> result = productService.findAllProducts(pageable, true, "laptop");

        assertEquals(1, result.getContent().size());
        assertEquals("Laptop Dell", result.getContent().get(0).getName());
        verify(productRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    void findAllProductsWithoutFiltersStillQueriesRepository() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Product> page = new PageImpl<>(List.of(product), pageable, 1);
        when(productRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(productMapper.toSummaryDto(product)).thenReturn(summaryDto);

        Page<ProductSummaryDto> result = productService.findAllProducts(pageable, null, null);

        assertEquals(1, result.getContent().size());
        verify(productRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    void getStatsReturnsCountsByStatus() {
        when(productRepository.count()).thenReturn(24L);
        when(productRepository.countByIsActive(true)).thenReturn(20L);
        when(productRepository.countByIsActive(false)).thenReturn(4L);

        StatusStatsDto stats = productService.getStats();

        assertEquals(24L, stats.getTotal());
        assertEquals(20L, stats.getActive());
        assertEquals(4L, stats.getInactive());
    }

    // -------------------------------------------------------------------------
    // Detalle
    // -------------------------------------------------------------------------

    @Test
    void findProductByIdReturnsDetail() {
        when(productRepository.findDetailById(productId)).thenReturn(Optional.of(product));
        when(productMapper.toDetail(product)).thenReturn(productDetail);

        ProductDetail result = productService.findProductById(productId);

        assertSame(productDetail, result);
        verify(productRepository).findDetailById(productId);
    }

    @Test
    void findProductByIdHidesCostForOperador() {
        ProductDetail detail = ProductDetail.builder()
                .id(productId)
                .name("Laptop Dell")
                .costPrice(new BigDecimal("800.00"))
                .build();
        when(productRepository.findDetailById(productId)).thenReturn(Optional.of(product));
        when(productMapper.toDetail(product)).thenReturn(detail);

        SecurityTestSupport.authenticate(UserRole.OPERADOR);
        ProductDetail result = productService.findProductById(productId);

        assertNull(result.getCostPrice());
    }

    @Test
    void findProductByIdNotFoundThrows() {
        UUID nonExistentId = UUID.randomUUID();
        when(productRepository.findDetailById(nonExistentId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> productService.findProductById(nonExistentId));
        verify(productMapper, never()).toDetail(any());
    }

    // -------------------------------------------------------------------------
    // Creación
    // -------------------------------------------------------------------------

    @Test
    void createProductSuccess() {
        when(categoryRepository.findByIdActive(categoryId)).thenReturn(Optional.of(category));
        when(measurementUnitRepository.findByIdActive(unitId)).thenReturn(Optional.of(unit));
        when(skuGenerator.generateUniqueSku("Laptop Dell", "Electrónica", productRepository))
                .thenReturn("LAP-ELE-9Z9Z");
        when(productMapper.toEntity(createRequest)).thenReturn(product);
        when(productRepository.save(any(Product.class))).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(productDto);

        ProductDto result = productService.createProduct(createRequest);

        assertSame(productDto, result);
        assertEquals("LAP-ELE-9Z9Z", product.getSku());
        assertSame(category, product.getCategory());
        assertSame(unit, product.getUnit());
        assertNull(product.getSupplier());
        assertTrue(product.getIsActive());
        verify(productRepository).save(any(Product.class));
    }

    @Test
    void createProductAssignsActiveSupplierWhenProvided() {
        createRequest.setSupplierId(supplierId);
        when(categoryRepository.findByIdActive(categoryId)).thenReturn(Optional.of(category));
        when(measurementUnitRepository.findByIdActive(unitId)).thenReturn(Optional.of(unit));
        when(supplierRepository.findByIdAndIsActiveTrue(supplierId)).thenReturn(Optional.of(supplier));
        when(skuGenerator.generateUniqueSku(anyString(), anyString(), eq(productRepository)))
                .thenReturn("LAP-ELE-9Z9Z");
        when(productMapper.toEntity(createRequest)).thenReturn(product);
        when(productRepository.save(any(Product.class))).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(productDto);

        productService.createProduct(createRequest);

        assertSame(supplier, product.getSupplier());
        verify(supplierRepository).findByIdAndIsActiveTrue(supplierId);
    }

    @Test
    void createProductWithMissingCategoryThrows() {
        when(categoryRepository.findByIdActive(categoryId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> productService.createProduct(createRequest));
        verifyNoInteractions(skuGenerator);
        verify(productRepository, never()).save(any());
    }

    @Test
    void createProductWithMissingUnitThrows() {
        when(categoryRepository.findByIdActive(categoryId)).thenReturn(Optional.of(category));
        when(measurementUnitRepository.findByIdActive(unitId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> productService.createProduct(createRequest));
        verifyNoInteractions(skuGenerator);
        verify(productRepository, never()).save(any());
    }

    @Test
    void createProductWithMissingSupplierThrows() {
        UUID nonExistentSupplierId = UUID.randomUUID();
        createRequest.setSupplierId(nonExistentSupplierId);
        when(categoryRepository.findByIdActive(categoryId)).thenReturn(Optional.of(category));
        when(measurementUnitRepository.findByIdActive(unitId)).thenReturn(Optional.of(unit));
        when(supplierRepository.findByIdAndIsActiveTrue(nonExistentSupplierId)).thenReturn(Optional.empty());
        when(supplierRepository.findById(nonExistentSupplierId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> productService.createProduct(createRequest));
        verify(productRepository, never()).save(any());
    }

    @Test
    void createProductWithInactiveSupplierThrowsBusinessException() {
        Supplier inactiveSupplier = Supplier.builder()
                .name("Proveedor Inactivo")
                .nit("987654321")
                .contactName("Luis")
                .email("luis@proveedor.com")
                .phone("3009998877")
                .address("Calle 9")
                .isActive(false)
                .build();
        inactiveSupplier.setId(supplierId);
        createRequest.setSupplierId(supplierId);
        when(categoryRepository.findByIdActive(categoryId)).thenReturn(Optional.of(category));
        when(measurementUnitRepository.findByIdActive(unitId)).thenReturn(Optional.of(unit));
        when(supplierRepository.findByIdAndIsActiveTrue(supplierId)).thenReturn(Optional.empty());
        when(supplierRepository.findById(supplierId)).thenReturn(Optional.of(inactiveSupplier));

        assertThrows(BusinessException.class, () -> productService.createProduct(createRequest));
        verify(productRepository, never()).save(any());
    }

    @Test
    void createProductWithMinStockGreaterThanMaxStockThrows() {
        createRequest.setMinStock(new BigDecimal("600.00"));
        createRequest.setMaxStock(new BigDecimal("500.00"));
        when(categoryRepository.findByIdActive(categoryId)).thenReturn(Optional.of(category));
        when(measurementUnitRepository.findByIdActive(unitId)).thenReturn(Optional.of(unit));

        assertThrows(InvalidRequestException.class, () -> productService.createProduct(createRequest));
        verifyNoInteractions(skuGenerator);
        verify(productRepository, never()).save(any());
    }

    @Test
    void createProductWithDuplicatedBarcodeThrows() {
        createRequest.setBarcode("7501234567890");
        when(categoryRepository.findByIdActive(categoryId)).thenReturn(Optional.of(category));
        when(measurementUnitRepository.findByIdActive(unitId)).thenReturn(Optional.of(unit));
        when(productRepository.findByBarcodeAndIsActiveTrue("7501234567890"))
                .thenReturn(Optional.of(product));

        assertThrows(BusinessException.class, () -> productService.createProduct(createRequest));
        verifyNoInteractions(skuGenerator);
        verify(productRepository, never()).save(any());
    }

    // -------------------------------------------------------------------------
    // Actualización
    // -------------------------------------------------------------------------

    @Test
    void updateProductRegeneratesSkuWhenNameChanges() {
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(skuGenerator.generateUniqueSku("Laptop Dell Pro", "Electrónica", productRepository))
                .thenReturn("LAP-ELE-7C4D");
        when(productRepository.save(any(Product.class))).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(productDto);

        ProductDto result = productService.updateProduct(productId, updateRequest);

        assertSame(productDto, result);
        verify(skuGenerator).generateUniqueSku("Laptop Dell Pro", "Electrónica", productRepository);
        verify(productMapper).updateEntity(eq(updateRequest), any(Product.class));
        verify(productRepository).save(any(Product.class));
    }

    @Test
    void updateProductRegeneratesSkuWhenCategoryChanges() {
        UUID newCategoryId = UUID.randomUUID();
        Category newCategory = Category.builder()
                .name("Informática")
                .description("Productos de informática")
                .isActive(true)
                .build();
        newCategory.setId(newCategoryId);
        updateRequest = UpdateProductRequest.builder().categoryId(newCategoryId).build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(categoryRepository.findByIdActive(newCategoryId)).thenReturn(Optional.of(newCategory));
        when(skuGenerator.generateUniqueSku("Laptop Dell", "Informática", productRepository))
                .thenReturn("LAP-INF-1A2B");
        when(productRepository.save(any(Product.class))).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(productDto);

        productService.updateProduct(productId, updateRequest);

        verify(skuGenerator).generateUniqueSku("Laptop Dell", "Informática", productRepository);
        assertSame(newCategory, product.getCategory());
    }

    @Test
    void updateProductDoesNotRegenerateSkuWhenOnlyPriceChanges() {
        updateRequest = UpdateProductRequest.builder().salePrice(new BigDecimal("2000.00")).build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(productDto);

        productService.updateProduct(productId, updateRequest);

        verify(skuGenerator, never()).generateUniqueSku(anyString(), anyString(), any());
        verify(productRepository).save(any(Product.class));
    }

    @Test
    void updateProductNotFoundThrows() {
        UUID nonExistentId = UUID.randomUUID();
        when(productRepository.findById(nonExistentId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> productService.updateProduct(nonExistentId, updateRequest));
        verify(productRepository, never()).save(any());
    }

    @Test
    void updateProductWithDuplicatedBarcodeThrows() {
        updateRequest = UpdateProductRequest.builder().barcode("7501234567890").build();
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.findByBarcodeExcluding("7501234567890", productId))
                .thenReturn(Optional.of(product));

        assertThrows(BusinessException.class, () -> productService.updateProduct(productId, updateRequest));
        verify(productRepository, never()).save(any());
    }

    @Test
    void updateProductWithMinStockGreaterThanCurrentMaxStockThrows() {
        updateRequest = UpdateProductRequest.builder().minStock(new BigDecimal("600.00")).build();
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));

        assertThrows(InvalidRequestException.class,
                () -> productService.updateProduct(productId, updateRequest));
        verify(productRepository, never()).save(any());
    }

    // -------------------------------------------------------------------------
    // Eliminación
    // -------------------------------------------------------------------------

    @Test
    void deleteProductRemovesImagesAndEntity() {
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));

        productService.deleteProduct(productId);

        verify(productImageService).deleteAllImagesFromS3(productId);
        verify(productRepository).delete(product);
    }

    @Test
    void deleteProductNotFoundThrows() {
        UUID nonExistentId = UUID.randomUUID();
        when(productRepository.findById(nonExistentId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> productService.deleteProduct(nonExistentId));
        verifyNoInteractions(productImageService);
        verify(productRepository, never()).delete(any(Product.class));
    }

    // -------------------------------------------------------------------------
    // Actualización — unidad, proveedor y estado
    // -------------------------------------------------------------------------

    @Test
    void updateProductChangesUnitWhenRequested() {
        UUID newUnitId = UUID.randomUUID();
        MeasurementUnit newUnit = MeasurementUnit.builder()
                .name("Caja")
                .abbreviation("cj")
                .type(UnitType.QUANTITY)
                .isActive(true)
                .isBaseUnit(true)
                .build();
        newUnit.setId(newUnitId);
        updateRequest = UpdateProductRequest.builder().unitId(newUnitId).build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(measurementUnitRepository.findByIdActive(newUnitId)).thenReturn(Optional.of(newUnit));
        when(productRepository.save(any(Product.class))).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(productDto);

        productService.updateProduct(productId, updateRequest);

        assertSame(newUnit, product.getUnit());
        verify(measurementUnitRepository).findByIdActive(newUnitId);
    }

    @Test
    void updateProductWithMissingNewUnitThrows() {
        UUID newUnitId = UUID.randomUUID();
        updateRequest = UpdateProductRequest.builder().unitId(newUnitId).build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(measurementUnitRepository.findByIdActive(newUnitId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> productService.updateProduct(productId, updateRequest));
        verify(productRepository, never()).save(any());
    }

    @Test
    void updateProductChangesSupplierWhenRequested() {
        UUID newSupplierId = UUID.randomUUID();
        Supplier newSupplier = Supplier.builder()
                .name("Proveedor Nuevo")
                .nit("555555555")
                .isActive(true)
                .build();
        newSupplier.setId(newSupplierId);
        updateRequest = UpdateProductRequest.builder().supplierId(newSupplierId).build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(supplierRepository.findByIdAndIsActiveTrue(newSupplierId)).thenReturn(Optional.of(newSupplier));
        when(productRepository.save(any(Product.class))).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(productDto);

        productService.updateProduct(productId, updateRequest);

        assertSame(newSupplier, product.getSupplier());
    }

    @Test
    void updateProductWithInactiveSupplierThrowsBusinessException() {
        UUID newSupplierId = UUID.randomUUID();
        Supplier inactiveSupplier = Supplier.builder()
                .name("Proveedor Inactivo")
                .nit("666666666")
                .isActive(false)
                .build();
        inactiveSupplier.setId(newSupplierId);
        updateRequest = UpdateProductRequest.builder().supplierId(newSupplierId).build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(supplierRepository.findByIdAndIsActiveTrue(newSupplierId)).thenReturn(Optional.empty());
        when(supplierRepository.findById(newSupplierId)).thenReturn(Optional.of(inactiveSupplier));

        assertThrows(BusinessException.class, () -> productService.updateProduct(productId, updateRequest));
        verify(productRepository, never()).save(any());
    }

    @Test
    void updateProductWithMissingSupplierThrows() {
        UUID newSupplierId = UUID.randomUUID();
        updateRequest = UpdateProductRequest.builder().supplierId(newSupplierId).build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(supplierRepository.findByIdAndIsActiveTrue(newSupplierId)).thenReturn(Optional.empty());
        when(supplierRepository.findById(newSupplierId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> productService.updateProduct(productId, updateRequest));
        verify(productRepository, never()).save(any());
    }

    @Test
    void updateProductAppliesIsActive() {
        updateRequest = UpdateProductRequest.builder().isActive(false).build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(productDto);

        productService.updateProduct(productId, updateRequest);

        assertFalse(product.getIsActive());
    }

    @Test
    void updateProductWithSameCategoryDoesNotRegenerateSku() {
        updateRequest = UpdateProductRequest.builder().categoryId(categoryId).build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(productDto);

        productService.updateProduct(productId, updateRequest);

        verify(categoryRepository, never()).findByIdActive(any());
        verify(skuGenerator, never()).generateUniqueSku(anyString(), anyString(), any());
        assertEquals("LAP-ELE-4F2A", product.getSku());
    }

    @Test
    void updateProductWithMissingNewCategoryThrows() {
        UUID newCategoryId = UUID.randomUUID();
        updateRequest = UpdateProductRequest.builder().categoryId(newCategoryId).build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(categoryRepository.findByIdActive(newCategoryId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> productService.updateProduct(productId, updateRequest));
        verify(productRepository, never()).save(any());
    }

    @Test
    void updateProductWithMaxStockBelowCurrentMinStockThrows() {
        updateRequest = UpdateProductRequest.builder().maxStock(new BigDecimal("5.00")).build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));

        assertThrows(InvalidRequestException.class, () -> productService.updateProduct(productId, updateRequest));
        verify(productRepository, never()).save(any());
    }

    @Test
    void updateProductWithSameUnitSkipsLookup() {
        updateRequest = UpdateProductRequest.builder().unitId(unitId).build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(productDto);

        productService.updateProduct(productId, updateRequest);

        verify(measurementUnitRepository, never()).findByIdActive(any());
    }

    @Test
    void updateProductWithSameSupplierSkipsLookup() {
        updateRequest = UpdateProductRequest.builder().supplierId(supplierId).build();

        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(productDto);

        productService.updateProduct(productId, updateRequest);

        verify(supplierRepository, never()).findByIdAndIsActiveTrue(any());
    }
}

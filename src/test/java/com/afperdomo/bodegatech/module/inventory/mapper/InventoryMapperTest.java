package com.afperdomo.bodegatech.module.inventory.mapper;

import com.afperdomo.bodegatech.config.AwsProperties;
import com.afperdomo.bodegatech.module.inventory.dto.response.InventoryDto;
import com.afperdomo.bodegatech.module.inventory.dto.response.InventorySummaryDto;
import com.afperdomo.bodegatech.module.inventory.entity.Inventory;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.warehouse.entity.Warehouse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitarios de {@link InventoryMapper}, incluyendo la lógica propia
 * (cantidad disponible, stock bajo y URL pública de la imagen).
 */
class InventoryMapperTest {

    private static final String PUBLIC_URL = "https://cdn.test";

    private InventoryMapperImpl mapper;
    private Product product;
    private Warehouse warehouse;

    @BeforeEach
    void setUp() {
        AwsProperties.S3Properties s3 = new AwsProperties.S3Properties();
        s3.setPublicUrl(PUBLIC_URL);
        AwsProperties awsProperties = new AwsProperties();
        awsProperties.setS3(s3);

        mapper = new InventoryMapperImpl();
        mapper.awsProperties = awsProperties;

        product = Product.builder()
                .name("Laptop Dell")
                .sku("LAP-ELE-0001")
                .salePrice(new BigDecimal("1500.00"))
                .costPrice(new BigDecimal("800.00"))
                .minStock(new BigDecimal("20.00"))
                .maxStock(new BigDecimal("500.00"))
                .mainImageKey("products/1/main.jpg")
                .build();
        product.setId(UUID.randomUUID());

        warehouse = Warehouse.builder()
                .name("Bodega Principal")
                .code("BDG-001")
                .location("Planta 1")
                .description("Bodega principal")
                .build();
        warehouse.setId(UUID.randomUUID());
    }

    @Test
    void toSummaryDtoMapsAllFieldsAndMarksLowStock() {
        Inventory inventory = inventory("10.00", "2.00");

        InventorySummaryDto result = mapper.toSummaryDto(inventory);

        assertThat(result.getProductId()).isEqualTo(product.getId());
        assertThat(result.getProductName()).isEqualTo("Laptop Dell");
        assertThat(result.getProductSku()).isEqualTo("LAP-ELE-0001");
        assertThat(result.getWarehouseId()).isEqualTo(warehouse.getId());
        assertThat(result.getWarehouseName()).isEqualTo("Bodega Principal");
        assertThat(result.getWarehouseCode()).isEqualTo("BDG-001");
        assertThat(result.getAvailableQuantity()).isEqualByComparingTo("8.00");
        assertThat(result.getMinStock()).isEqualByComparingTo("20.00");
        assertThat(result.getIsLowStock()).isTrue();
        assertThat(result.getMainImageUrl()).isEqualTo(PUBLIC_URL + "/products/1/main.jpg");
    }

    @Test
    void toSummaryDtoMarksNotLowStockWhenQuantityIsAboveMinimum() {
        Inventory inventory = inventory("30.00", "2.00");

        assertThat(mapper.toSummaryDto(inventory).getIsLowStock()).isFalse();
    }

    @Test
    void toSummaryDtoHandlesNullProductAndWarehouse() {
        Inventory inventory = Inventory.builder()
                .quantity(new BigDecimal("5.00"))
                .reservedQuantity(new BigDecimal("1.00"))
                .build();

        InventorySummaryDto result = mapper.toSummaryDto(inventory);

        assertThat(result.getProductId()).isNull();
        assertThat(result.getProductName()).isNull();
        assertThat(result.getWarehouseId()).isNull();
        assertThat(result.getWarehouseName()).isNull();
        assertThat(result.getMinStock()).isNull();
        assertThat(result.getIsLowStock()).isFalse();
        assertThat(result.getMainImageUrl()).isNull();
        assertThat(result.getAvailableQuantity()).isEqualByComparingTo("4.00");
    }

    @Test
    void toSummaryDtoReturnsNullForNullInventory() {
        assertThat(mapper.toSummaryDto(null)).isNull();
    }

    @Test
    void productInfoMapsProductAndMainImage() {
        InventoryDto.ProductInfo result = mapper.productInfo(product);

        assertThat(result.getId()).isEqualTo(product.getId());
        assertThat(result.getName()).isEqualTo("Laptop Dell");
        assertThat(result.getSku()).isEqualTo("LAP-ELE-0001");
        assertThat(result.getSalePrice()).isEqualByComparingTo("1500.00");
        assertThat(result.getCostPrice()).isEqualByComparingTo("800.00");
        assertThat(result.getMinStock()).isEqualByComparingTo("20.00");
        assertThat(result.getMaxStock()).isEqualByComparingTo("500.00");
        assertThat(result.getMainImageUrl()).isEqualTo(PUBLIC_URL + "/products/1/main.jpg");
    }

    @Test
    void productInfoReturnsNullForNullProduct() {
        assertThat(mapper.productInfo(null)).isNull();
    }

    @Test
    void warehouseInfoMapsWarehouseAndHandlesNull() {
        InventoryDto.WarehouseInfo result = InventoryMapper.warehouseInfo(warehouse);

        assertThat(result.getId()).isEqualTo(warehouse.getId());
        assertThat(result.getName()).isEqualTo("Bodega Principal");
        assertThat(result.getCode()).isEqualTo("BDG-001");
        assertThat(result.getLocation()).isEqualTo("Planta 1");
        assertThat(result.getDescription()).isEqualTo("Bodega principal");
        assertThat(InventoryMapper.warehouseInfo(null)).isNull();
    }

    private Inventory inventory(String quantity, String reserved) {
        return Inventory.builder()
                .product(product)
                .warehouse(warehouse)
                .quantity(new BigDecimal(quantity))
                .reservedQuantity(new BigDecimal(reserved))
                .build();
    }
}

package com.afperdomo.bodegatech.module.inventorymovement.mapper;

import com.afperdomo.bodegatech.config.AwsProperties;
import com.afperdomo.bodegatech.module.inventorymovement.dto.response.InventoryMovementDto;
import com.afperdomo.bodegatech.module.inventorymovement.dto.response.InventoryMovementSummaryDto;
import com.afperdomo.bodegatech.module.inventorymovement.dto.response.MovementDetailDto;
import com.afperdomo.bodegatech.module.inventorymovement.entity.InventoryMovement;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementDetail;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.supplier.entity.Supplier;
import com.afperdomo.bodegatech.module.warehouse.entity.Warehouse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitarios de {@link InventoryMovementMapper}, incluyendo la lógica
 * propia de detalles y URLs públicas.
 */
class InventoryMovementMapperTest {

    private static final String PUBLIC_URL = "https://cdn.test";

    private InventoryMovementMapperImpl mapper;
    private Warehouse warehouse;
    private Supplier supplier;
    private Product product;

    @BeforeEach
    void setUp() {
        AwsProperties.S3Properties s3 = new AwsProperties.S3Properties();
        s3.setPublicUrl(PUBLIC_URL);
        AwsProperties awsProperties = new AwsProperties();
        awsProperties.setS3(s3);

        mapper = new InventoryMovementMapperImpl();
        mapper.awsProperties = awsProperties;

        warehouse = Warehouse.builder()
                .name("Bodega Principal")
                .code("BDG-001")
                .build();
        warehouse.setId(UUID.randomUUID());

        supplier = Supplier.builder()
                .name("Proveedor ABC")
                .nit("900123456")
                .build();
        supplier.setId(UUID.randomUUID());

        product = Product.builder()
                .name("Laptop Dell")
                .sku("LAP-ELE-0001")
                .mainImageKey("products/1/main.jpg")
                .build();
        product.setId(UUID.randomUUID());
    }

    @Test
    void toSummaryDtoMapsMovementAndDetailCount() {
        InventoryMovement movement = movement(List.of(detail("5.00", "10.00", "15.00")));

        InventoryMovementSummaryDto result = mapper.toSummaryDto(movement);

        assertThat(result.getId()).isEqualTo(movement.getId());
        assertThat(result.getType()).isEqualTo("PURCHASE_ENTRY");
        assertThat(result.getWarehouseName()).isEqualTo("Bodega Principal");
        assertThat(result.getWarehouseCode()).isEqualTo("BDG-001");
        assertThat(result.getSupplierName()).isEqualTo("Proveedor ABC");
        assertThat(result.getReferenceDocument()).isEqualTo("FAC-001");
        assertThat(result.getDetailCount()).isEqualTo(1);
    }

    @Test
    void toSummaryDtoHandlesNullWarehouseSupplierAndDetails() {
        InventoryMovement movement = InventoryMovement.builder()
                .type(MovementType.SALE_EXIT)
                .build();
        movement.setId(UUID.randomUUID());

        InventoryMovementSummaryDto result = mapper.toSummaryDto(movement);

        assertThat(result.getWarehouseName()).isNull();
        assertThat(result.getWarehouseCode()).isNull();
        assertThat(result.getSupplierName()).isNull();
        assertThat(result.getDetailCount()).isZero();
    }

    @Test
    void toSummaryDtoReturnsNullForNullMovement() {
        assertThat(mapper.toSummaryDto(null)).isNull();
    }

    @Test
    void toDetailDtoMapsProductAndStocks() {
        MovementDetailDto result = mapper.toDetailDto(detail("5.00", "10.00", "15.00"));

        assertThat(result.getProductId()).isEqualTo(product.getId());
        assertThat(result.getProductName()).isEqualTo("Laptop Dell");
        assertThat(result.getProductSku()).isEqualTo("LAP-ELE-0001");
        assertThat(result.getQuantity()).isEqualByComparingTo("5.00");
        assertThat(result.getPreviousStock()).isEqualByComparingTo("10.00");
        assertThat(result.getCurrentStock()).isEqualByComparingTo("15.00");
        assertThat(result.getMainImageUrl()).isEqualTo(PUBLIC_URL + "/products/1/main.jpg");
    }

    @Test
    void toDetailDtoReturnsNullForNullDetail() {
        assertThat(mapper.toDetailDto(null)).isNull();
    }

    @Test
    void toDetailDtoListMapsListAndHandlesNull() {
        assertThat(mapper.toDetailDtoList(null)).isNull();
        assertThat(mapper.toDetailDtoList(List.of(detail("1.00", "2.00", "3.00")))).hasSize(1);
    }

    @Test
    void staticInfoMappersHandleNullAndValues() {
        InventoryMovementDto.WarehouseInfo warehouseInfo =
                InventoryMovementMapper.warehouseInfo(warehouse);
        InventoryMovementDto.SupplierInfo supplierInfo =
                InventoryMovementMapper.supplierInfo(supplier);

        assertThat(warehouseInfo.getName()).isEqualTo("Bodega Principal");
        assertThat(warehouseInfo.getCode()).isEqualTo("BDG-001");
        assertThat(supplierInfo.getName()).isEqualTo("Proveedor ABC");
        assertThat(InventoryMovementMapper.warehouseInfo(null)).isNull();
        assertThat(InventoryMovementMapper.supplierInfo(null)).isNull();
    }

    private InventoryMovement movement(List<MovementDetail> details) {
        InventoryMovement movement = InventoryMovement.builder()
                .type(MovementType.PURCHASE_ENTRY)
                .warehouse(warehouse)
                .supplier(supplier)
                .referenceDocument("FAC-001")
                .observations("Entrada")
                .details(details)
                .build();
        movement.setId(UUID.randomUUID());
        return movement;
    }

    private MovementDetail detail(String quantity, String previous, String current) {
        return MovementDetail.builder()
                .product(product)
                .quantity(new BigDecimal(quantity))
                .previousStock(new BigDecimal(previous))
                .currentStock(new BigDecimal(current))
                .build();
    }
}

package com.afperdomo.bodegatech.module.inventorymovement;

import com.afperdomo.bodegatech.module.category.entity.Category;
import com.afperdomo.bodegatech.module.category.repository.CategoryRepository;
import com.afperdomo.bodegatech.module.inventorymovement.entity.InventoryMovement;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementDetail;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import com.afperdomo.bodegatech.module.inventorymovement.repository.InventoryMovementRepository;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.product.repository.ProductRepository;
import com.afperdomo.bodegatech.module.supplier.entity.Supplier;
import com.afperdomo.bodegatech.module.supplier.repository.SupplierRepository;
import com.afperdomo.bodegatech.module.unit.entity.MeasurementUnit;
import com.afperdomo.bodegatech.module.unit.enums.UnitType;
import com.afperdomo.bodegatech.module.unit.repository.MeasurementUnitRepository;
import com.afperdomo.bodegatech.module.warehouse.entity.Warehouse;
import com.afperdomo.bodegatech.module.warehouse.repository.WarehouseRepository;
import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests de integración de {@link InventoryMovementRepository} contra PostgreSQL real.
 * Verifican que los listados y el detalle no disparen consultas por fila (N+1).
 */
class InventoryMovementRepositoryTest extends AbstractPostgresIntegrationSupport {

    @Autowired
    private InventoryMovementRepository movementRepository;

    @Autowired
    private WarehouseRepository warehouseRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private MeasurementUnitRepository unitRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private Category category;
    private MeasurementUnit unit;
    private Warehouse warehouse;
    private Supplier supplier;
    private Product productA;
    private Product productB;

    @BeforeEach
    void setUp() {
        category = categoryRepository.save(Category.builder()
                .name("Categoría " + shortId())
                .isActive(true)
                .build());
        unit = unitRepository.save(MeasurementUnit.builder()
                .name("Unidad " + shortId())
                .abbreviation("u" + shortId())
                .type(UnitType.QUANTITY)
                .isBaseUnit(true)
                .isActive(true)
                .build());

        warehouse = warehouseRepository.save(Warehouse.builder()
                .name("Bodega " + shortId())
                .code("W-" + shortId())
                .description("Bodega de prueba")
                .isActive(true)
                .build());
        supplier = supplierRepository.save(Supplier.builder()
                .name("Proveedor " + shortId())
                .nit("NIT-" + shortId())
                .contactName("Contacto")
                .email("proveedor-" + shortId() + "@example.com")
                .phone("3000000000")
                .address("Dirección")
                .isActive(true)
                .build());
        productA = productRepository.save(product("Producto A"));
        productB = productRepository.save(product("Producto B"));
    }

    @Test
    void findAllFetchesWarehouseSupplierAndDetailCountWithoutNPlusOne() {
        for (int i = 0; i < 3; i++) {
            movementRepository.save(movement());
        }

        entityManager.flush();
        entityManager.clear();
        Statistics statistics = statistics();
        statistics.clear();

        Page<InventoryMovement> page = movementRepository.findAll(PageRequest.of(0, 10));

        assertThat(page.getContent()).hasSize(3);
        assertThat(page.getContent()).allSatisfy(movement -> {
            assertThat(movement.getWarehouse().getName()).isNotBlank();
            assertThat(movement.getSupplier().getName()).isNotBlank();
            assertThat(movement.getDetails()).hasSize(2);
        });
        assertThat(statistics.getPrepareStatementCount())
                .as("contenido + count + un batch de detalles")
                .isLessThanOrEqualTo(3);
    }

    @Test
    void findByIdFetchesDetailsAndTheirProductsWithoutNPlusOne() {
        InventoryMovement saved = movementRepository.save(movement());

        entityManager.flush();
        entityManager.clear();
        Statistics statistics = statistics();
        statistics.clear();

        InventoryMovement movement = movementRepository.findById(saved.getId()).orElseThrow();

        assertThat(movement.getWarehouse().getName()).isNotBlank();
        assertThat(movement.getSupplier().getName()).isNotBlank();
        assertThat(movement.getDetails()).hasSize(2);
        assertThat(movement.getDetails())
                .allSatisfy(detail -> assertThat(detail.getProduct().getName()).isNotBlank());
        assertThat(statistics.getPrepareStatementCount())
                .as("una sola consulta para todo el detalle")
                .isLessThanOrEqualTo(2);
    }

    private Statistics statistics() {
        return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    private InventoryMovement movement() {
        InventoryMovement movement = InventoryMovement.builder()
                .type(MovementType.PURCHASE_ENTRY)
                .warehouse(warehouse)
                .supplier(supplier)
                .referenceDocument("FAC-" + shortId())
                .build();
        movement.addDetail(detail(productA, "5.0000"));
        movement.addDetail(detail(productB, "3.0000"));
        return movement;
    }

    private MovementDetail detail(Product product, String quantity) {
        return MovementDetail.builder()
                .product(product)
                .quantity(new BigDecimal(quantity))
                .previousStock(BigDecimal.ZERO)
                .currentStock(new BigDecimal(quantity))
                .build();
    }

    private Product product(String name) {
        return Product.builder()
                .name(name + " " + shortId())
                .salePrice(new BigDecimal("10.00"))
                .costPrice(new BigDecimal("5.00"))
                .sku("SKU-" + shortId())
                .category(category)
                .unit(unit)
                .isActive(true)
                .build();
    }

    private String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}

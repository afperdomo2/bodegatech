package com.afperdomo.bodegatech.module.inventory;

import com.afperdomo.bodegatech.module.category.entity.Category;
import com.afperdomo.bodegatech.module.category.repository.CategoryRepository;
import com.afperdomo.bodegatech.module.inventory.entity.Inventory;
import com.afperdomo.bodegatech.module.inventory.repository.InventoryRepository;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.product.repository.ProductRepository;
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
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests de integración de {@link InventoryRepository} contra PostgreSQL real.
 */
class InventoryRepositoryTest extends AbstractPostgresIntegrationSupport {

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private MeasurementUnitRepository unitRepository;

    @Autowired
    private WarehouseRepository warehouseRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private Product productA;
    private Product productB;
    private Warehouse warehouseA;
    private Warehouse warehouseB;
    private Inventory inventoryA;

    @BeforeEach
    void setUp() {
        Category category = categoryRepository.save(Category.builder()
                .name("Categoría " + shortId())
                .isActive(true)
                .build());
        MeasurementUnit unit = unitRepository.save(MeasurementUnit.builder()
                .name("Unidad " + shortId())
                .abbreviation("u" + shortId())
                .type(UnitType.QUANTITY)
                .isBaseUnit(true)
                .isActive(true)
                .build());

        warehouseA = warehouseRepository.save(warehouse("Bodega A"));
        warehouseB = warehouseRepository.save(warehouse("Bodega B"));
        productA = productRepository.save(product("Producto A", category, unit));
        productB = productRepository.save(product("Producto B", category, unit));

        inventoryA = inventoryRepository.save(inventory(productA, warehouseA, "10.0000"));
        inventoryRepository.save(inventory(productB, warehouseB, "20.0000"));
    }

    @Test
    void findByProductIdAndWarehouseIdReturnsTheExactPair() {
        assertThat(inventoryRepository.findByProductIdAndWarehouseId(productA.getId(), warehouseA.getId()))
                .contains(inventoryA);
        assertThat(inventoryRepository.findByProductIdAndWarehouseId(productA.getId(), warehouseB.getId()))
                .isEmpty();
    }

    @Test
    void existsByProductIdAndWarehouseIdReflectsTheExactPair() {
        assertThat(inventoryRepository.existsByProductIdAndWarehouseId(productA.getId(), warehouseA.getId()))
                .isTrue();
        assertThat(inventoryRepository.existsByProductIdAndWarehouseId(productA.getId(), warehouseB.getId()))
                .isFalse();
    }

    @Test
    void findByIdRawReturnsTheInventory() {
        assertThat(inventoryRepository.findByIdRaw(inventoryA.getId()))
                .isPresent()
                .get()
                .extracting(Inventory::getId)
                .isEqualTo(inventoryA.getId());
    }

    @Test
    void findByIdRawReturnsEmptyForUnknownId() {
        assertThat(inventoryRepository.findByIdRaw(UUID.randomUUID())).isEmpty();
    }

    @Test
    void findAllFetchesProductAndWarehouseWithoutNPlusOne() {
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        Page<Inventory> page = inventoryRepository.findAll(Specification.allOf(), PageRequest.of(0, 10));

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getContent()).allSatisfy(inventory -> {
            assertThat(inventory.getProduct().getName()).isNotBlank();
            assertThat(inventory.getWarehouse().getName()).isNotBlank();
        });
        assertThat(statistics.getPrepareStatementCount())
                .as("sentencias para una página: contenido (+ count)")
                .isLessThanOrEqualTo(2);
    }

    private Warehouse warehouse(String name) {
        return Warehouse.builder()
                .name(name + " " + shortId())
                .code("W-" + shortId())
                .description("Bodega de prueba")
                .isActive(true)
                .build();
    }

    private Product product(String name, Category category, MeasurementUnit unit) {
        return Product.builder()
                .name(name)
                .salePrice(new BigDecimal("10.00"))
                .costPrice(new BigDecimal("5.00"))
                .sku("SKU-" + shortId())
                .category(category)
                .unit(unit)
                .isActive(true)
                .build();
    }

    private Inventory inventory(Product product, Warehouse warehouse, String quantity) {
        return Inventory.builder()
                .product(product)
                .warehouse(warehouse)
                .quantity(new BigDecimal(quantity))
                .reservedQuantity(BigDecimal.ZERO)
                .build();
    }

    private String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}

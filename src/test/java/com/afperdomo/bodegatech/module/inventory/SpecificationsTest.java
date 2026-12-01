package com.afperdomo.bodegatech.module.inventory;

import com.afperdomo.bodegatech.module.category.entity.Category;
import com.afperdomo.bodegatech.module.category.repository.CategoryRepository;
import com.afperdomo.bodegatech.module.category.repository.CategorySpecifications;
import com.afperdomo.bodegatech.module.inventory.entity.Inventory;
import com.afperdomo.bodegatech.module.inventory.repository.InventoryRepository;
import com.afperdomo.bodegatech.module.inventory.repository.InventorySpecifications;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.product.repository.ProductRepository;
import com.afperdomo.bodegatech.module.unit.entity.MeasurementUnit;
import com.afperdomo.bodegatech.module.unit.enums.UnitType;
import com.afperdomo.bodegatech.module.unit.repository.MeasurementUnitRepository;
import com.afperdomo.bodegatech.module.unit.repository.MeasurementUnitSpecifications;
import com.afperdomo.bodegatech.module.warehouse.entity.Warehouse;
import com.afperdomo.bodegatech.module.warehouse.repository.WarehouseRepository;
import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests de integración de las Specifications contra PostgreSQL real.
 */
class SpecificationsTest extends AbstractPostgresIntegrationSupport {

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private MeasurementUnitRepository unitRepository;

    @Autowired
    private WarehouseRepository warehouseRepository;

    private final Pageable pageable = PageRequest.of(0, 10);

    private Category activeCategory;
    private Category inactiveCategory;
    private MeasurementUnit baseMass;
    private Warehouse warehouseA;
    private Warehouse warehouseB;
    private Inventory inventoryA;
    private Inventory inventoryB;
    private Inventory inventoryC;

    @BeforeEach
    void setUp() {
        activeCategory = categoryRepository.save(category("Activa", true));
        inactiveCategory = categoryRepository.save(category("Inactiva", false));

        baseMass = unitRepository.save(unit("Base masa", UnitType.MASS, true, true));
        unitRepository.save(unit("Base volumen", UnitType.VOLUME, true, true));
        unitRepository.save(unit("Derivada masa", UnitType.MASS, false, true));

        warehouseA = warehouseRepository.save(warehouse("Bodega A"));
        warehouseB = warehouseRepository.save(warehouse("Bodega B"));

        Product productA = productRepository.save(product("Producto A", activeCategory, baseMass, "5.00"));
        Product productB = productRepository.save(product("Producto B", activeCategory, baseMass, "5.00"));

        inventoryA = inventoryRepository.save(inventory(productA, warehouseA, "5.00"));
        inventoryB = inventoryRepository.save(inventory(productB, warehouseA, "6.00"));
        inventoryC = inventoryRepository.save(inventory(productA, warehouseB, "4.00"));
    }

    @Test
    void inventorySpecificationFiltersByWarehouse() {
        List<Inventory> result = inventoryRepository
                .findAll(InventorySpecifications.hasWarehouseId(warehouseA.getId()), pageable)
                .getContent();

        assertThat(result)
                .extracting(Inventory::getId)
                .containsExactlyInAnyOrder(inventoryA.getId(), inventoryB.getId())
                .doesNotContain(inventoryC.getId());
    }

    @Test
    void inventorySpecificationFiltersByProduct() {
        UUID productAId = inventoryA.getProduct().getId();

        List<Inventory> result = inventoryRepository
                .findAll(InventorySpecifications.hasProductId(productAId), pageable)
                .getContent();

        assertThat(result)
                .extracting(Inventory::getId)
                .containsExactlyInAnyOrder(inventoryA.getId(), inventoryC.getId())
                .doesNotContain(inventoryB.getId());
    }

    @Test
    void inventoryLowStockIncludesQuantityEqualToMinStockAndExcludesAboveIt() {
        List<Inventory> result = inventoryRepository
                .findAll(InventorySpecifications.hasLowStock(), pageable)
                .getContent();

        assertThat(result)
                .extracting(Inventory::getId)
                .containsExactlyInAnyOrder(inventoryA.getId(), inventoryC.getId())
                .doesNotContain(inventoryB.getId());
    }

    @Test
    void inventorySpecificationSearchesByProductNameIgnoringCase() {
        List<Inventory> result = inventoryRepository
                .findAll(InventorySpecifications.matchesSearch("producto a"), pageable)
                .getContent();

        assertThat(result)
                .extracting(Inventory::getId)
                .containsExactlyInAnyOrder(inventoryA.getId(), inventoryC.getId())
                .doesNotContain(inventoryB.getId());
    }

    @Test
    void inventorySpecificationSearchesByProductSku() {
        String sku = inventoryB.getProduct().getSku();

        List<Inventory> result = inventoryRepository
                .findAll(InventorySpecifications.matchesSearch(sku.toLowerCase()), pageable)
                .getContent();

        assertThat(result)
                .extracting(Inventory::getId)
                .containsExactly(inventoryB.getId());
    }

    @Test
    void categorySpecificationFiltersByActiveStatusAndKeepsAllWhenNull() {
        assertThat(categoryRepository.findAll(CategorySpecifications.hasActiveStatus(true), pageable).getContent())
                .extracting(Category::getId)
                .contains(activeCategory.getId())
                .doesNotContain(inactiveCategory.getId());

        assertThat(categoryRepository.findAll(CategorySpecifications.hasActiveStatus(false), pageable).getContent())
                .extracting(Category::getId)
                .contains(inactiveCategory.getId())
                .doesNotContain(activeCategory.getId());

        assertThat(categoryRepository.findAll(CategorySpecifications.hasActiveStatus(null), pageable).getContent())
                .extracting(Category::getId)
                .contains(activeCategory.getId(), inactiveCategory.getId());
    }

    @Test
    void unitSpecificationCombinesBaseTypeAndActiveStatus() {
        Specification<MeasurementUnit> spec = MeasurementUnitSpecifications.isBase()
                .and(MeasurementUnitSpecifications.hasType(UnitType.MASS))
                .and(MeasurementUnitSpecifications.hasActiveStatus(true));

        List<MeasurementUnit> result = unitRepository.findAll(spec, pageable).getContent();

        assertThat(result)
                .extracting(MeasurementUnit::getId)
                .containsExactly(baseMass.getId());
    }

    private Category category(String name, boolean active) {
        return Category.builder()
                .name(name + " " + shortId())
                .isActive(active)
                .build();
    }

    private MeasurementUnit unit(String name, UnitType type, boolean base, boolean active) {
        return MeasurementUnit.builder()
                .name(name + " " + shortId())
                .abbreviation("u" + shortId())
                .type(type)
                .isBaseUnit(base)
                .isActive(active)
                .build();
    }

    private Warehouse warehouse(String name) {
        return Warehouse.builder()
                .name(name + " " + shortId())
                .code("W-" + shortId())
                .description("Bodega de prueba")
                .isActive(true)
                .build();
    }

    private Product product(String name, Category category, MeasurementUnit unit, String minStock) {
        return Product.builder()
                .name(name + " " + shortId())
                .salePrice(new BigDecimal("10.00"))
                .costPrice(new BigDecimal("5.00"))
                .minStock(new BigDecimal(minStock))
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

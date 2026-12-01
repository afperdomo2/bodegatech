package com.afperdomo.bodegatech.module.dashboard;

import com.afperdomo.bodegatech.module.category.entity.Category;
import com.afperdomo.bodegatech.module.category.repository.CategoryRepository;
import com.afperdomo.bodegatech.module.dashboard.repository.DashboardRepository;
import com.afperdomo.bodegatech.module.inventory.entity.Inventory;
import com.afperdomo.bodegatech.module.inventory.repository.InventoryRepository;
import com.afperdomo.bodegatech.module.inventorymovement.entity.InventoryMovement;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementDetail;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import com.afperdomo.bodegatech.module.inventorymovement.repository.InventoryMovementRepository;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.product.repository.ProductRepository;
import com.afperdomo.bodegatech.module.unit.entity.MeasurementUnit;
import com.afperdomo.bodegatech.module.unit.enums.UnitType;
import com.afperdomo.bodegatech.module.unit.repository.MeasurementUnitRepository;
import com.afperdomo.bodegatech.module.warehouse.entity.Warehouse;
import com.afperdomo.bodegatech.module.warehouse.repository.WarehouseRepository;
import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests de integración de {@link DashboardRepository} contra PostgreSQL real.
 * Verifican la agregación SQL (valor, stock bajo, bodegas, serie y actividad).
 */
class DashboardRepositoryTest extends AbstractPostgresIntegrationSupport {

    @Autowired
    private DashboardRepository dashboardRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private MeasurementUnitRepository unitRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private WarehouseRepository warehouseRepository;

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private InventoryMovementRepository movementRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private InventoryMovement newestToday;
    private InventoryMovement oldestToday;
    private InventoryMovement yesterdayExit;

    @BeforeEach
    void setUp() {
        LocalDate today = LocalDate.now();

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

        Warehouse activeWarehouse = warehouseRepository.save(warehouse("Bodega activa", true));
        Warehouse inactiveWarehouse = warehouseRepository.save(warehouse("Bodega inactiva", false));

        Product lowStockProduct = productRepository.save(product("Producto bajo", category, unit,
                "5.00", "10.00"));
        Product emptyProduct = productRepository.save(product("Producto sin stock", category, unit,
                "10.00", "5.00"));

        inventoryRepository.save(inventory(lowStockProduct, activeWarehouse, "5.0000"));
        inventoryRepository.save(inventory(emptyProduct, activeWarehouse, "0.0000"));
        inventoryRepository.save(inventory(lowStockProduct, inactiveWarehouse, "20.0000"));

        newestToday = movementRepository.save(movement(MovementType.PURCHASE_ENTRY, activeWarehouse,
                lowStockProduct, "5.0000"));
        oldestToday = movementRepository.save(movement(MovementType.PURCHASE_ENTRY, activeWarehouse,
                lowStockProduct, "30.0000"));
        yesterdayExit = movementRepository.save(movement(MovementType.SALE_EXIT, activeWarehouse,
                emptyProduct, "10.0000"));

        movementRepository.flush();
        setCreatedAt(newestToday.getId(), today.atTime(12, 0));
        setCreatedAt(oldestToday.getId(), today.atTime(10, 0));
        setCreatedAt(yesterdayExit.getId(), today.minusDays(1).atTime(9, 0));
    }

    @Test
    void findInventoryAggregatesSumsValueAndCountsLowAndEmptyStock() {
        DashboardRepository.InventoryAggregates aggregates = dashboardRepository.findInventoryAggregates();

        assertThat(aggregates.getInventoryValue()).isEqualByComparingTo("125.0000");
        assertThat(aggregates.getLowStockCount()).isEqualTo(2);
        assertThat(aggregates.getCriticalStockCount()).isEqualTo(1);
    }

    @Test
    void countWarehousesSplitsActiveAndInactive() {
        DashboardRepository.WarehouseAggregates aggregates = dashboardRepository.countWarehouses();

        assertThat(aggregates.getActiveWarehouses()).isEqualTo(1);
        assertThat(aggregates.getInactiveWarehouses()).isEqualTo(1);
    }

    @Test
    void findDailyMovementsGroupsUnitsByDayAndDirection() {
        LocalDate today = LocalDate.now();

        List<DashboardRepository.DailyMovement> rows = dashboardRepository.findDailyMovements(
                today.minusDays(2).atStartOfDay(),
                List.of(MovementType.PURCHASE_ENTRY.name()));

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).getDay()).isEqualTo(today.minusDays(1));
        assertThat(rows.get(0).getEntries()).isEqualByComparingTo("0");
        assertThat(rows.get(0).getExits()).isEqualByComparingTo("10.0000");
        assertThat(rows.get(1).getDay()).isEqualTo(today);
        assertThat(rows.get(1).getEntries()).isEqualByComparingTo("35.0000");
        assertThat(rows.get(1).getExits()).isEqualByComparingTo("0");
    }

    @Test
    void countMovementsBetweenExcludesTheUpperBound() {
        LocalDate today = LocalDate.now();

        assertThat(dashboardRepository.countMovementsBetween(
                today.atStartOfDay(), today.plusDays(1).atStartOfDay())).isEqualTo(2);
        assertThat(dashboardRepository.countMovementsBetween(
                today.minusDays(1).atStartOfDay(), today.atStartOfDay())).isEqualTo(1);
    }

    @Test
    void findRecentMovementsAggregatesDetailsAndHonoursTheLimit() {
        List<DashboardRepository.RecentMovement> recent = dashboardRepository.findRecentMovements(2);

        assertThat(recent).hasSize(2);
        assertThat(recent.get(0).getId()).isEqualTo(newestToday.getId());
        assertThat(recent.get(0).getType()).isEqualTo(MovementType.PURCHASE_ENTRY.name());
        assertThat(recent.get(0).getUnits()).isEqualByComparingTo("5.0000");
        assertThat(recent.get(0).getItemCount()).isEqualTo(1);
        assertThat(recent.get(0).getOccurredAt()).isEqualTo(LocalDate.now().atTime(12, 0));
        assertThat(recent.get(1).getId()).isEqualTo(oldestToday.getId());
    }

    private void setCreatedAt(UUID movementId, LocalDateTime createdAt) {
        entityManager.createNativeQuery(
                        "UPDATE inventory_movements SET created_at = :createdAt WHERE id = :id")
                .setParameter("createdAt", createdAt)
                .setParameter("id", movementId)
                .executeUpdate();
    }

    private Warehouse warehouse(String name, boolean isActive) {
        return Warehouse.builder()
                .name(name + " " + shortId())
                .code("W-" + shortId())
                .description("Bodega de prueba")
                .isActive(isActive)
                .build();
    }

    private Product product(String name, Category category, MeasurementUnit unit,
                            String costPrice, String minStock) {
        return Product.builder()
                .name(name)
                .salePrice(new BigDecimal("20.00"))
                .costPrice(new BigDecimal(costPrice))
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

    private InventoryMovement movement(MovementType type, Warehouse warehouse, Product product,
                                       String quantity) {
        InventoryMovement movement = InventoryMovement.builder()
                .type(type)
                .warehouse(warehouse)
                .build();
        movement.addDetail(MovementDetail.builder()
                .product(product)
                .quantity(new BigDecimal(quantity))
                .previousStock(BigDecimal.ZERO)
                .currentStock(new BigDecimal(quantity))
                .build());
        return movement;
    }

    private String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}

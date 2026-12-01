package com.afperdomo.bodegatech.module.report;

import com.afperdomo.bodegatech.module.category.entity.Category;
import com.afperdomo.bodegatech.module.category.repository.CategoryRepository;
import com.afperdomo.bodegatech.module.inventory.entity.Inventory;
import com.afperdomo.bodegatech.module.inventory.repository.InventoryRepository;
import com.afperdomo.bodegatech.module.inventorymovement.entity.InventoryMovement;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementDetail;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import com.afperdomo.bodegatech.module.inventorymovement.repository.InventoryMovementRepository;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.product.repository.ProductRepository;
import com.afperdomo.bodegatech.module.report.repository.ReportRepository;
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
 * Tests de integración de {@link ReportRepository} contra PostgreSQL real.
 * Verifican las ventanas actual/anterior, la serie y el ranking por producto.
 */
class ReportRepositoryTest extends AbstractPostgresIntegrationSupport {

    private static final List<String> EXIT_TYPES = List.of(
            MovementType.SALE_EXIT.name(),
            MovementType.TRANSFER_EXIT.name(),
            MovementType.ADJUSTMENT_NEG.name());

    @Autowired
    private ReportRepository reportRepository;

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

    private Product productA;
    private Product productB;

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
        Warehouse warehouse = warehouseRepository.save(Warehouse.builder()
                .name("Bodega " + shortId())
                .code("W-" + shortId())
                .description("Bodega de prueba")
                .isActive(true)
                .build());

        productA = productRepository.save(product("Producto A", category, unit));
        productB = productRepository.save(product("Producto B", category, unit));

        inventoryRepository.save(inventory(productA, warehouse, "100.0000"));
        inventoryRepository.save(inventory(productB, warehouse, "50.0000"));

        InventoryMovement entryToday = movementRepository.save(
                movement(MovementType.PURCHASE_ENTRY, warehouse, productA, "30.0000", "30.0000"));
        InventoryMovement exitToday = movementRepository.save(
                movement(MovementType.SALE_EXIT, warehouse, productB, "10.0000", "0.0000"));
        InventoryMovement exitYesterday = movementRepository.save(
                movement(MovementType.SALE_EXIT, warehouse, productA, "5.0000", "10.0000"));
        InventoryMovement entryYesterday = movementRepository.save(
                movement(MovementType.PURCHASE_ENTRY, warehouse, productB, "20.0000", "50.0000"));

        movementRepository.flush();
        setCreatedAt(entryToday.getId(), today.atTime(11, 0));
        setCreatedAt(exitToday.getId(), today.atTime(12, 0));
        setCreatedAt(exitYesterday.getId(), today.minusDays(1).atTime(9, 0));
        setCreatedAt(entryYesterday.getId(), today.minusDays(1).atTime(8, 0));
    }

    @Test
    void findExitVolumeComparesCurrentAndPreviousWindows() {
        LocalDate today = LocalDate.now();

        ReportRepository.PeriodComparison comparison = reportRepository.findExitVolume(
                today.atStartOfDay(), today.minusDays(1).atStartOfDay(),
                today.plusDays(1).atStartOfDay(), EXIT_TYPES);

        assertThat(comparison.getCurrent()).isEqualByComparingTo("10.0000");
        assertThat(comparison.getPrevious()).isEqualByComparingTo("5.0000");
    }

    @Test
    void findStockoutIncidentsCountsDistinctProductsWithZeroStock() {
        LocalDate today = LocalDate.now();

        ReportRepository.CountComparison comparison = reportRepository.findStockoutIncidents(
                today.atStartOfDay(), today.minusDays(1).atStartOfDay(),
                today.plusDays(1).atStartOfDay());

        assertThat(comparison.getCurrent()).isEqualTo(1);
        assertThat(comparison.getPrevious()).isZero();
    }

    @Test
    void findTotalStockSumsAllInventories() {
        assertThat(reportRepository.findTotalStock()).isEqualByComparingTo("150.0000");
    }

    @Test
    void findSeriesGroupsUnitsByDay() {
        LocalDate today = LocalDate.now();

        List<ReportRepository.SeriesPoint> series = reportRepository.findSeries(
                today.minusDays(1).atStartOfDay(), today.plusDays(1).atStartOfDay(), "day",
                List.of(MovementType.PURCHASE_ENTRY.name()), EXIT_TYPES);

        assertThat(series).hasSize(2);
        assertThat(series.get(0).getPeriodStart()).isEqualTo(today.minusDays(1));
        assertThat(series.get(0).getEntries()).isEqualByComparingTo("20.0000");
        assertThat(series.get(0).getExits()).isEqualByComparingTo("5.0000");
        assertThat(series.get(1).getPeriodStart()).isEqualTo(today);
        assertThat(series.get(1).getEntries()).isEqualByComparingTo("30.0000");
        assertThat(series.get(1).getExits()).isEqualByComparingTo("10.0000");
    }

    @Test
    void findTopProductsRanksByCurrentExitUnitsAndKeepsPreviousUnits() {
        LocalDate today = LocalDate.now();

        List<ReportRepository.TopProductRow> top = reportRepository.findTopProducts(
                today.atStartOfDay(), today.minusDays(1).atStartOfDay(),
                today.plusDays(1).atStartOfDay(), EXIT_TYPES, 5);

        assertThat(top).hasSize(1);
        assertThat(top.get(0).getSku()).isEqualTo(productB.getSku());
        assertThat(top.get(0).getName()).isEqualTo(productB.getName());
        assertThat(top.get(0).getUnits()).isEqualByComparingTo("10.0000");
        assertThat(top.get(0).getPreviousUnits()).isEqualByComparingTo("0");
    }

    private void setCreatedAt(UUID movementId, LocalDateTime createdAt) {
        entityManager.createNativeQuery(
                        "UPDATE inventory_movements SET created_at = :createdAt WHERE id = :id")
                .setParameter("createdAt", createdAt)
                .setParameter("id", movementId)
                .executeUpdate();
    }

    private Product product(String name, Category category, MeasurementUnit unit) {
        return Product.builder()
                .name(name + " " + shortId())
                .salePrice(new BigDecimal("20.00"))
                .costPrice(new BigDecimal("10.00"))
                .minStock(new BigDecimal("5.00"))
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
                                       String quantity, String currentStock) {
        InventoryMovement movement = InventoryMovement.builder()
                .type(type)
                .warehouse(warehouse)
                .build();
        movement.addDetail(MovementDetail.builder()
                .product(product)
                .quantity(new BigDecimal(quantity))
                .previousStock(BigDecimal.ZERO)
                .currentStock(new BigDecimal(currentStock))
                .build());
        return movement;
    }

    private String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}

package com.afperdomo.bodegatech.module.product;

import com.afperdomo.bodegatech.module.category.entity.Category;
import com.afperdomo.bodegatech.module.category.repository.CategoryRepository;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.product.repository.ProductRepository;
import com.afperdomo.bodegatech.module.product.repository.ProductSpecifications;
import com.afperdomo.bodegatech.module.unit.entity.MeasurementUnit;
import com.afperdomo.bodegatech.module.unit.enums.UnitType;
import com.afperdomo.bodegatech.module.unit.repository.MeasurementUnitRepository;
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
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests de integración de {@link ProductRepository} contra PostgreSQL real.
 */
class ProductRepositoryTest extends AbstractPostgresIntegrationSupport {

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
    }

    @Test
    void findAllActiveReturnsOnlyActiveProducts() {
        Product activeOne = productRepository.save(product("Activo 1", "SKU-A1-" + shortId(), true));
        Product activeTwo = productRepository.save(product("Activo 2", "SKU-A2-" + shortId(), true));
        productRepository.save(product("Inactivo", "SKU-I1-" + shortId(), false));

        Page<Product> result = productRepository.findAllActive(PageRequest.of(0, 10));

        assertThat(result.getContent())
                .extracting(Product::getId)
                .containsExactlyInAnyOrder(activeOne.getId(), activeTwo.getId());
        assertThat(result.getContent()).allMatch(product -> Boolean.TRUE.equals(product.getIsActive()));
    }

    @Test
    void findAllInactiveReturnsOnlyInactiveProducts() {
        productRepository.save(product("Activo", "SKU-A3-" + shortId(), true));
        Product inactive = productRepository.save(product("Inactivo", "SKU-I2-" + shortId(), false));

        Page<Product> result = productRepository.findAllInactive(PageRequest.of(0, 10));

        assertThat(result.getContent())
                .extracting(Product::getId)
                .containsExactly(inactive.getId());
        assertThat(result.getContent()).allMatch(product -> !Boolean.TRUE.equals(product.getIsActive()));
    }

    @Test
    void findByIdActiveReturnsActiveAndExcludesInactive() {
        Product active = productRepository.save(product("Activo", "SKU-A4-" + shortId(), true));
        Product inactive = productRepository.save(product("Inactivo", "SKU-I3-" + shortId(), false));

        assertThat(productRepository.findByIdActive(active.getId())).isPresent();
        assertThat(productRepository.findByIdActive(inactive.getId())).isEmpty();
    }

    @Test
    void findByBarcodeAndIsActiveTrueOnlyReturnsActiveProducts() {
        Product active = productRepository.save(
                productWithBarcode("Activo", "SKU-A5-" + shortId(), "750111" + shortId(), true));
        Product inactive = productRepository.save(
                productWithBarcode("Inactivo", "SKU-I4-" + shortId(), "750222" + shortId(), false));

        assertThat(productRepository.findByBarcodeAndIsActiveTrue(active.getBarcode()))
                .contains(active);
        assertThat(productRepository.findByBarcodeAndIsActiveTrue(inactive.getBarcode()))
                .isEmpty();
    }

    @Test
    void findByBarcodeExcludingIgnoresTheGivenProduct() {
        Product first = productRepository.save(
                productWithBarcode("Primero", "SKU-B1-" + shortId(), "750333" + shortId(), true));
        Product second = productRepository.save(
                productWithBarcode("Segundo", "SKU-B2-" + shortId(), "750444" + shortId(), true));

        assertThat(productRepository.findByBarcodeExcluding(first.getBarcode(), first.getId()))
                .isEmpty();
        assertThat(productRepository.findByBarcodeExcluding(first.getBarcode(), second.getId()))
                .contains(first);
    }

    @Test
    void skuExistsReturnsTrueOnlyForPersistedSku() {
        Product saved = productRepository.save(product("Producto", "SKU-EXISTS-" + shortId(), true));

        assertThat(productRepository.skuExists(saved.getSku())).isTrue();
        assertThat(productRepository.skuExists("SKU-NO-EXISTE-" + shortId())).isFalse();
    }

    @Test
    void findAllFetchesCategoryAndUnitWithoutNPlusOne() {
        saveActiveProducts(5);

        assertListingUsesAtMostTwoStatements(() -> productRepository.findAll(PageRequest.of(0, 10)));
    }

    @Test
    void findAllActiveFetchesCategoryAndUnitWithoutNPlusOne() {
        saveActiveProducts(5);

        assertListingUsesAtMostTwoStatements(() -> productRepository.findAllActive(PageRequest.of(0, 10)));
    }

    @Test
    void searchMatchesNameIgnoringCase() {
        String token = shortId();
        Product laptop = productRepository.save(product("Laptop " + token, "SKU-S1-" + token, true));
        productRepository.save(product("Mouse " + token, "SKU-S2-" + token, true));

        Page<Product> result = productRepository.findAll(
                ProductSpecifications.matchesSearch("LAPTOP " + token), PageRequest.of(0, 10));

        assertThat(result.getContent()).extracting(Product::getId).containsExactly(laptop.getId());
    }

    @Test
    void searchMatchesSkuAndBarcode() {
        String token = shortId();
        Product bySku = productRepository.save(product("Teclado " + token, "SKU-TECLADO-" + token, true));
        Product byBarcode = productRepository.save(
                productWithBarcode("Monitor " + token, "SKU-MON-" + token, "750777" + token, true));

        assertThat(productRepository.findAll(
                        ProductSpecifications.matchesSearch(bySku.getSku().toLowerCase()), PageRequest.of(0, 10))
                .getContent()).extracting(Product::getId).containsExactly(bySku.getId());
        assertThat(productRepository.findAll(
                        ProductSpecifications.matchesSearch(byBarcode.getBarcode()), PageRequest.of(0, 10))
                .getContent()).extracting(Product::getId).containsExactly(byBarcode.getId());
    }

    @Test
    void searchWithBlankTermReturnsEveryProduct() {
        String token = shortId();
        Product saved = productRepository.save(product("Producto " + token, "SKU-BLANK-" + token, true));

        assertThat(productRepository.findAll(
                        ProductSpecifications.matchesSearch("   "), PageRequest.of(0, 10))
                .getContent()).extracting(Product::getId).contains(saved.getId());
    }

    @Test
    void specificationListingFetchesCategoryAndUnitWithoutNPlusOne() {
        saveActiveProducts(5);

        assertListingUsesAtMostTwoStatements(() -> productRepository.findAll(
                ProductSpecifications.hasActiveStatus(true), PageRequest.of(0, 10)));
    }

    @Test
    void findDetailByIdFetchesRelationsInOneQuery() {
        Product saved = productRepository.save(product("Detalle", "SKU-D1-" + shortId(), true));

        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        Product found = productRepository.findDetailById(saved.getId()).orElseThrow();

        assertThat(found.getCategory().getName()).isNotBlank();
        assertThat(found.getUnit().getAbbreviation()).isNotBlank();
        assertThat(found.getImages()).isEmpty();
        assertThat(statistics.getPrepareStatementCount())
                .as("una sola consulta para el detalle")
                .isEqualTo(1);
    }

    /**
     * Verifica que una página de listado no dispare selects por fila al leer las
     * relaciones LAZY. Se limpia la sesión antes de medir para que el grafo de
     * entidad (y no la caché de primer nivel) sea quien resuelva categoría y unidad.
     */
    private void assertListingUsesAtMostTwoStatements(Supplier<Page<Product>> listing) {
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        Page<Product> page = listing.get();

        assertThat(page.getContent()).isNotEmpty();
        assertThat(page.getContent()).allSatisfy(product -> {
            assertThat(product.getCategory().getName()).isNotBlank();
            assertThat(product.getUnit().getAbbreviation()).isNotBlank();
        });
        assertThat(statistics.getPrepareStatementCount())
                .as("sentencias para una página: contenido (+ count)")
                .isLessThanOrEqualTo(2);
    }

    private void saveActiveProducts(int count) {
        for (int i = 0; i < count; i++) {
            productRepository.save(product("Activo " + i, "SKU-N1-" + i + "-" + shortId(), true));
        }
    }

    private Product product(String name, String sku, boolean active) {
        return Product.builder()
                .name(name)
                .description("Producto de prueba")
                .salePrice(new BigDecimal("10.00"))
                .costPrice(new BigDecimal("5.00"))
                .minStock(new BigDecimal("1.00"))
                .maxStock(new BigDecimal("100.00"))
                .sku(sku)
                .category(category)
                .unit(unit)
                .isActive(active)
                .build();
    }

    private Product productWithBarcode(String name, String sku, String barcode, boolean active) {
        Product product = product(name, sku, active);
        product.setBarcode(barcode);
        return product;
    }

    private String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}

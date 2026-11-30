package com.afperdomo.bodegatech.module.category;

import com.afperdomo.bodegatech.module.category.entity.Category;
import com.afperdomo.bodegatech.module.category.repository.CategoryRepository;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.product.repository.ProductRepository;
import com.afperdomo.bodegatech.module.unit.entity.MeasurementUnit;
import com.afperdomo.bodegatech.module.unit.enums.UnitType;
import com.afperdomo.bodegatech.module.unit.repository.MeasurementUnitRepository;
import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests de integración de {@link CategoryRepository} contra PostgreSQL real.
 */
class CategoryRepositoryTest extends AbstractPostgresIntegrationSupport {

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private MeasurementUnitRepository unitRepository;

    private MeasurementUnit unit;

    @BeforeEach
    void setUp() {
        unit = unitRepository.save(MeasurementUnit.builder()
                .name("Unidad " + shortId())
                .abbreviation("u" + shortId())
                .type(UnitType.QUANTITY)
                .isBaseUnit(true)
                .isActive(true)
                .build());
    }

    @Test
    void findByNameIgnoreCaseReturnsMatchIgnoringCase() {
        Category saved = categoryRepository.save(category("Electrónica " + shortId()));

        Optional<Category> result = categoryRepository.findByNameIgnoreCase(saved.getName().toUpperCase());

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(saved.getId());
    }

    @Test
    void findByNameIgnoreCaseReturnsEmptyWhenNameDoesNotExist() {
        assertThat(categoryRepository.findByNameIgnoreCase("No existe " + shortId())).isEmpty();
    }

    @Test
    void findByIdActiveReturnsOnlyActiveCategories() {
        Category active = categoryRepository.save(category("Activa " + shortId()));
        Category inactive = categoryRepository.save(category("Inactiva " + shortId(), false));

        assertThat(categoryRepository.findByIdActive(active.getId())).isPresent();
        assertThat(categoryRepository.findByIdActive(inactive.getId())).isEmpty();
    }

    @Test
    void countByCategoryIdCountsAllProductsOfTheCategory() {
        Category first = categoryRepository.save(category("Primera " + shortId()));
        Category second = categoryRepository.save(category("Segunda " + shortId()));

        productRepository.save(product("Producto A", first, true));
        productRepository.save(product("Producto B", first, false));
        productRepository.save(product("Producto C", second, true));

        assertThat(categoryRepository.countByCategoryId(first.getId())).isEqualTo(2L);
        assertThat(categoryRepository.countByCategoryId(second.getId())).isEqualTo(1L);
    }

    private Category category(String name) {
        return category(name, true);
    }

    private Category category(String name, boolean active) {
        return Category.builder()
                .name(name)
                .description("Categoría de prueba")
                .isActive(active)
                .build();
    }

    private Product product(String name, Category category, boolean active) {
        return Product.builder()
                .name(name)
                .salePrice(new BigDecimal("10.00"))
                .costPrice(new BigDecimal("5.00"))
                .sku("SKU-" + shortId())
                .category(category)
                .unit(unit)
                .isActive(active)
                .build();
    }

    private String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}

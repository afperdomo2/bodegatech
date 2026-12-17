package com.afperdomo.bodegatech.module.product;

import com.afperdomo.bodegatech.module.category.entity.Category;
import com.afperdomo.bodegatech.module.category.repository.CategoryRepository;
import com.afperdomo.bodegatech.module.product.entity.ImageStatus;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.product.entity.ProductImage;
import com.afperdomo.bodegatech.module.product.repository.ProductImageRepository;
import com.afperdomo.bodegatech.module.product.repository.ProductRepository;
import com.afperdomo.bodegatech.module.unit.entity.MeasurementUnit;
import com.afperdomo.bodegatech.module.unit.enums.UnitType;
import com.afperdomo.bodegatech.module.unit.repository.MeasurementUnitRepository;
import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests de integración de {@link ProductImageRepository} contra PostgreSQL real.
 */
class ProductImageRepositoryTest extends AbstractPostgresIntegrationSupport {

    @Autowired
    private ProductImageRepository productImageRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private MeasurementUnitRepository unitRepository;

    @Autowired
    private EntityManager entityManager;

    private Product product;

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

        product = productRepository.save(Product.builder()
                .name("Producto " + shortId())
                .salePrice(new BigDecimal("10.00"))
                .costPrice(new BigDecimal("5.00"))
                .sku("SKU-" + shortId())
                .category(category)
                .unit(unit)
                .isActive(true)
                .build());
    }

    @Test
    void existsByProductIdAndFileKeyReflectsTheExactPair() {
        productImageRepository.save(image("products/" + product.getId() + "/a.jpg", ImageStatus.PROCESSING));

        assertThat(productImageRepository.existsByProductIdAndFileKey(
                product.getId(), "products/" + product.getId() + "/a.jpg")).isTrue();
        assertThat(productImageRepository.existsByProductIdAndFileKey(
                product.getId(), "products/" + product.getId() + "/otra.jpg")).isFalse();
    }

    @Test
    void findByProductIdAndStatusReturnsOnlyImagesInThatStatus() {
        ProductImage readyOne = image("key-ready-1", ImageStatus.READY);
        ProductImage processing = image("key-processing", ImageStatus.PROCESSING);
        ProductImage readyTwo = image("key-ready-2", ImageStatus.READY);
        productImageRepository.saveAll(List.of(readyOne, processing, readyTwo));
        entityManager.flush();

        List<ProductImage> result = productImageRepository
                .findByProductIdAndStatusOrderByCreatedAtAsc(product.getId(), ImageStatus.READY);

        assertThat(result)
                .extracting(ProductImage::getId)
                .containsExactlyInAnyOrder(readyOne.getId(), readyTwo.getId())
                .doesNotContain(processing.getId());
    }

    @Test
    void setAllImagesNotMainLeavesOnlyTheTargetImageAsMain() {
        UUID targetId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();

        productImageRepository.save(image(targetId, "key-target", ImageStatus.READY, true));
        productImageRepository.save(image(otherId, "key-other", ImageStatus.READY, true));

        productImageRepository.setAllImagesNotMain(product.getId(), targetId);
        entityManager.flush();
        entityManager.clear();

        assertThat(productImageRepository.findById(targetId).orElseThrow().getIsMain()).isTrue();
        assertThat(productImageRepository.findById(otherId).orElseThrow().getIsMain()).isFalse();
    }

    @Test
    void countByStatusCountsOnlyMatchingImages() {
        productImageRepository.save(image("key-ready", ImageStatus.READY));
        productImageRepository.save(image("key-processing-1", ImageStatus.PROCESSING));
        productImageRepository.save(image("key-processing-2", ImageStatus.PROCESSING));
        entityManager.flush();

        assertThat(productImageRepository.countByStatus(ImageStatus.PROCESSING)).isEqualTo(2);
        assertThat(productImageRepository.countByStatus(ImageStatus.READY)).isEqualTo(1);
    }

    private ProductImage image(String fileKey, ImageStatus status) {
        return image(UUID.randomUUID(), fileKey, status, false);
    }

    private ProductImage image(UUID id, String fileKey, ImageStatus status, boolean isMain) {
        return ProductImage.builder()
                .id(id)
                .product(product)
                .fileKey(fileKey)
                .status(status)
                .isMain(isMain)
                .build();
    }

    private String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}

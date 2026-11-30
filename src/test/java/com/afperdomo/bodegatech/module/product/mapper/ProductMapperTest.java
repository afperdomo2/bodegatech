package com.afperdomo.bodegatech.module.product.mapper;

import com.afperdomo.bodegatech.config.AwsProperties;
import com.afperdomo.bodegatech.module.category.entity.Category;
import com.afperdomo.bodegatech.module.product.dto.request.CreateProductRequest;
import com.afperdomo.bodegatech.module.product.dto.request.UpdateProductRequest;
import com.afperdomo.bodegatech.module.product.dto.response.ProductDetail;
import com.afperdomo.bodegatech.module.product.dto.response.ProductDto;
import com.afperdomo.bodegatech.module.product.dto.response.ProductSummaryDto;
import com.afperdomo.bodegatech.module.product.entity.ImageStatus;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.product.entity.ProductImage;
import com.afperdomo.bodegatech.module.supplier.entity.Supplier;
import com.afperdomo.bodegatech.module.unit.entity.MeasurementUnit;
import com.afperdomo.bodegatech.module.unit.enums.UnitType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitarios de {@link ProductMapper}.
 *
 * <p>La implementación generada ({@code ProductMapperImpl}) está excluida de
 * JaCoCo; esta clase prueba la lógica escrita a mano en el mapper abstracto:
 * relaciones, imágenes READY, URLs públicas y nulls.
 */
class ProductMapperTest {

    private static final String PUBLIC_URL = "https://cdn.test";

    private ProductMapperImpl mapper;
    private Category category;
    private MeasurementUnit unit;
    private Supplier supplier;
    private Product product;

    @BeforeEach
    void setUp() {
        AwsProperties.S3Properties s3 = new AwsProperties.S3Properties();
        s3.setPublicUrl(PUBLIC_URL);
        AwsProperties awsProperties = new AwsProperties();
        awsProperties.setS3(s3);

        mapper = new ProductMapperImpl();
        mapper.awsProperties = awsProperties;

        category = Category.builder().name("Electrónica").build();
        category.setId(UUID.randomUUID());

        unit = MeasurementUnit.builder()
                .name("Unidad")
                .abbreviation("und")
                .type(UnitType.QUANTITY)
                .build();
        unit.setId(UUID.randomUUID());

        supplier = Supplier.builder()
                .name("Proveedor ABC")
                .nit("900123456")
                .build();
        supplier.setId(UUID.randomUUID());

        product = Product.builder()
                .name("Laptop Dell")
                .description("Laptop de 15 pulgadas")
                .salePrice(new BigDecimal("1500.00"))
                .costPrice(new BigDecimal("800.00"))
                .minStock(new BigDecimal("10.00"))
                .maxStock(new BigDecimal("500.00"))
                .sku("LAP-ELE-0001")
                .category(category)
                .unit(unit)
                .supplier(supplier)
                .mainImageKey("products/1/main.jpg")
                .isActive(true)
                .build();
        product.setId(UUID.randomUUID());
    }

    @Test
    void toSummaryDtoMapsCategoryUnitAndMainImage() {
        ProductSummaryDto result = mapper.toSummaryDto(product);

        assertThat(result.getCategoryId()).isEqualTo(category.getId());
        assertThat(result.getCategoryName()).isEqualTo("Electrónica");
        assertThat(result.getUnitId()).isEqualTo(unit.getId());
        assertThat(result.getUnitName()).isEqualTo("Unidad");
        assertThat(result.getUnitAbbreviation()).isEqualTo("und");
        assertThat(result.getMainImageUrl()).isEqualTo(PUBLIC_URL + "/products/1/main.jpg");
    }

    @Test
    void toDetailMapsOnlyReadyImagesAndSupplier() {
        ProductImage ready = image("products/1/original.jpg", "products/1/thumb.jpg",
                "products/1/medium.jpg", ImageStatus.READY, true);
        ProductImage processing = image("products/1/pending.jpg", null, null,
                ImageStatus.PROCESSING, false);
        product.setImages(List.of(ready, processing));

        ProductDetail result = mapper.toDetail(product);

        assertThat(result.getSupplier().getId()).isEqualTo(supplier.getId());
        assertThat(result.getSupplier().getName()).isEqualTo("Proveedor ABC");
        assertThat(result.getSupplier().getNit()).isEqualTo("900123456");
        assertThat(result.getMainImageUrl()).isEqualTo(PUBLIC_URL + "/products/1/main.jpg");
        assertThat(result.getImages()).hasSize(1);

        assertThat(result.getImages().getFirst().getUrl())
                .isEqualTo(PUBLIC_URL + "/products/1/original.jpg");
        assertThat(result.getImages().getFirst().getThumbnailUrl())
                .isEqualTo(PUBLIC_URL + "/products/1/thumb.jpg");
        assertThat(result.getImages().getFirst().getMediumUrl())
                .isEqualTo(PUBLIC_URL + "/products/1/medium.jpg");
        assertThat(result.getImages().getFirst().getIsMain()).isTrue();
    }

    @Test
    void toDetailMapsImageWithoutVariants() {
        product.setImages(List.of(image("products/1/original.jpg", null, null,
                ImageStatus.READY, false)));

        ProductDetail result = mapper.toDetail(product);

        assertThat(result.getImages()).hasSize(1);
        assertThat(result.getImages().getFirst().getThumbnailUrl()).isNull();
        assertThat(result.getImages().getFirst().getMediumUrl()).isNull();
    }

    @Test
    void toDetailHandlesNullRelationsAndImages() {
        Product bare = Product.builder()
                .name("Sin relaciones")
                .salePrice(new BigDecimal("10.00"))
                .costPrice(new BigDecimal("5.00"))
                .sku("SKU-BARE")
                .category(null)
                .unit(null)
                .supplier(null)
                .mainImageKey(null)
                .images(null)
                .isActive(true)
                .build();

        ProductDetail result = mapper.toDetail(bare);

        assertThat(result.getCategoryId()).isNull();
        assertThat(result.getCategoryName()).isNull();
        assertThat(result.getUnitId()).isNull();
        assertThat(result.getUnitName()).isNull();
        assertThat(result.getUnitAbbreviation()).isNull();
        assertThat(result.getSupplier()).isNull();
        assertThat(result.getMainImageUrl()).isNull();
        assertThat(result.getImages()).isEmpty();
    }

    @Test
    void toDtoMapsSupplierAndMainImage() {
        ProductDto result = mapper.toDto(product);

        assertThat(result.getSupplier().getId()).isEqualTo(supplier.getId());
        assertThat(result.getSupplier().getName()).isEqualTo("Proveedor ABC");
        assertThat(result.getMainImageUrl()).isEqualTo(PUBLIC_URL + "/products/1/main.jpg");
    }

    @Test
    void toDtoHandlesNullSupplier() {
        product.setSupplier(null);

        assertThat(mapper.toDto(product).getSupplier()).isNull();
    }

    @Test
    void toEntityMapsCreateRequestWithoutRelations() {
        CreateProductRequest request = CreateProductRequest.builder()
                .name("Laptop Dell")
                .description("Laptop de 15 pulgadas")
                .salePrice(new BigDecimal("1500.00"))
                .costPrice(new BigDecimal("800.00"))
                .minStock(new BigDecimal("10.00"))
                .maxStock(new BigDecimal("500.00"))
                .categoryId(category.getId())
                .unitId(unit.getId())
                .barcode("7501234567890")
                .build();

        Product entity = mapper.toEntity(request);

        assertThat(entity.getName()).isEqualTo("Laptop Dell");
        assertThat(entity.getSalePrice()).isEqualByComparingTo("1500.00");
        assertThat(entity.getBarcode()).isEqualTo("7501234567890");
        assertThat(entity.getCategory()).isNull();
        assertThat(entity.getUnit()).isNull();
        assertThat(entity.getSupplier()).isNull();
    }

    @Test
    void updateEntityIgnoresNullFields() {
        UpdateProductRequest request = UpdateProductRequest.builder()
                .name("Laptop Dell Pro")
                .build();

        mapper.updateEntity(request, product);

        assertThat(product.getName()).isEqualTo("Laptop Dell Pro");
        assertThat(product.getSalePrice()).isEqualByComparingTo("1500.00");
    }

    private ProductImage image(String fileKey, String thumbnailKey, String mediumKey,
            ImageStatus status, boolean isMain) {
        return ProductImage.builder()
                .id(UUID.randomUUID())
                .product(product)
                .fileKey(fileKey)
                .thumbnailKey(thumbnailKey)
                .mediumKey(mediumKey)
                .status(status)
                .isMain(isMain)
                .build();
    }
}

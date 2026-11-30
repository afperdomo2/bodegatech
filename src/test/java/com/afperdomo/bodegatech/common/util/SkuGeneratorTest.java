package com.afperdomo.bodegatech.common.util;

import com.afperdomo.bodegatech.common.exception.SkuGenerationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests unitarios puros de {@link SkuGenerator}.
 * No usan Mockito: el validador se sustituye con un lambda.
 */
class SkuGeneratorTest {

    private static final String SKU_FORMAT = "^[A-Z0-9]{1,3}-[A-Z0-9]{1,3}-[0-9A-F]{4}$";
    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.ofEpochMilli(0x12345678L), ZoneOffset.UTC);

    private SkuGenerator skuGenerator;

    @BeforeEach
    void setUp() {
        skuGenerator = new SkuGenerator(FIXED_CLOCK);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void generateUniqueSkuWithInvalidNameThrows(String name) {
        AtomicInteger calls = new AtomicInteger();

        assertThatThrownBy(() -> skuGenerator.generateUniqueSku(name, "Electrónica", sku -> {
            calls.incrementAndGet();
            return false;
        }))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nombre");

        assertThat(calls).hasValue(0);
    }

    @Test
    void generateUniqueSkuWithoutCategoryUsesDefaultGen() {
        String sku = skuGenerator.generateUniqueSku("Laptop Dell", null, candidate -> false);

        assertThat(sku).matches("^LAP-GEN-[0-9A-F]{4}$");
    }

    @Test
    void generateSkuRemovesAccentsAndUppercases() {
        String sku = skuGenerator.generateSku("Electrónica", "Línea");

        assertThat(sku).matches("^ELE-LIN-[0-9A-F]{4}$");
    }

    @Test
    void generateSkuRemovesSpacesAndLowercase() {
        String sku = skuGenerator.generateSku("laptop dell", "  Mi  Categoria  ");

        assertThat(sku).matches("^LAP-MIC-[0-9A-F]{4}$");
    }

    @Test
    void generateSkuHandlesShortNames() {
        assertThat(skuGenerator.generateSku("TV", "Audio")).matches("^TV-AUD-[0-9A-F]{4}$");
        assertThat(skuGenerator.generateSku("A", "B")).matches("^A-B-[0-9A-F]{4}$");
    }

    @Test
    void generateSkuNormalizesEne() {
        String sku = skuGenerator.generateSku("Ñandú", "Genérica");

        assertThat(sku).matches("^NAN-GEN-[0-9A-F]{4}$");
    }

    @Test
    void generateSkuAlwaysMatchesFormat() {
        assertThat(skuGenerator.generateSku("Laptop Dell", "Electrónica")).matches(SKU_FORMAT);
    }

    @Test
    void generateSkuUsesInjectedClock() {
        assertThat(skuGenerator.generateSku("Laptop Dell", "Electrónica"))
                .isEqualTo("LAP-ELE-5678");
    }

    @Test
    void generateSkuPadsShortTimestamp() {
        SkuGenerator epochGenerator = new SkuGenerator(
                Clock.fixed(Instant.ofEpochMilli(0), ZoneOffset.UTC));

        assertThat(epochGenerator.generateSku("Laptop", "Electrónica"))
                .isEqualTo("LAP-ELE-0000");
    }

    @Test
    void generateUniqueSkuReturnsFirstCandidateWhenItDoesNotExist() {
        AtomicInteger calls = new AtomicInteger();

        String sku = skuGenerator.generateUniqueSku("Laptop Dell", "Electrónica", candidate -> {
            calls.incrementAndGet();
            return false;
        });

        assertThat(sku).matches("^LAP-ELE-[0-9A-F]{4}$");
        assertThat(calls).hasValue(1);
    }

    @Test
    void generateUniqueSkuRetriesWhenCandidateExists() {
        AtomicInteger calls = new AtomicInteger();

        String sku = skuGenerator.generateUniqueSku("Laptop Dell", "Electrónica",
                candidate -> calls.incrementAndGet() < 2);

        assertThat(sku).matches("^LAP-ELE-[0-9A-F]{4}$");
        assertThat(calls).hasValue(2);
    }

    @Test
    void generateUniqueSkuFailsAfterThreeCollisions() {
        AtomicInteger calls = new AtomicInteger();

        assertThatThrownBy(() -> skuGenerator.generateUniqueSku("Laptop Dell", "Electrónica", candidate -> {
            calls.incrementAndGet();
            return true;
        }))
                .isInstanceOf(SkuGenerationException.class)
                .hasMessageContaining("Laptop Dell")
                .hasMessageContaining("Electrónica")
                .hasMessageContaining("3");

        assertThat(calls).hasValue(3);
    }

    @Test
    void generateSkuWithBlankPartsDoesNotFail() {
        String sku = skuGenerator.generateSku(" ", "Categoría");

        assertThat(sku).matches("^-CAT-[0-9A-F]{4}$");
    }
}

package com.afperdomo.bodegatech.common.idempotency;

import com.afperdomo.bodegatech.common.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatNoException;

/**
 * Verifica el formato de la cabecera y la huella de la petición.
 */
class IdempotencyKeysTest {

    @Test
    void acceptsUuidAndSimpleCharacters() {
        assertThatNoException().isThrownBy(() -> IdempotencyKeys.requireValid("3f1a2b4c-5d6e-4f70-8a91-b2c3d4e5f607"));
        assertThat(IdempotencyKeys.requireValid("abc_DEF-123.4")).isEqualTo("abc_DEF-123.4");
    }

    @Test
    void rejectsMissingKey() {
        assertThatThrownBy(() -> IdempotencyKeys.requireValid(null))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("Idempotency-Key");
    }

    @Test
    void rejectsKeysWithSpacesOrInvalidLength() {
        assertThatThrownBy(() -> IdempotencyKeys.requireValid("no vale con espacios"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> IdempotencyKeys.requireValid("a".repeat(65)))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> IdempotencyKeys.requireValid(""))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void hashIsStableAndDependsOnMethodPathAndBody() {
        byte[] body = "{\"a\":1}".getBytes(StandardCharsets.UTF_8);

        String hash = IdempotencyKeys.hash("POST", "/api/movements", body);

        assertThat(hash).hasSize(64).matches("[0-9a-f]{64}");
        assertThat(IdempotencyKeys.hash("POST", "/api/movements", body)).isEqualTo(hash);
        assertThat(IdempotencyKeys.hash("PUT", "/api/movements", body)).isNotEqualTo(hash);
        assertThat(IdempotencyKeys.hash("POST", "/api/products", body)).isNotEqualTo(hash);
        assertThat(IdempotencyKeys.hash("POST", "/api/movements",
                "{\"a\":2}".getBytes(StandardCharsets.UTF_8))).isNotEqualTo(hash);
    }
}

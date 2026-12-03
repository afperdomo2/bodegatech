package com.afperdomo.bodegatech.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests unitarios de {@link DeploymentConfigValidator}.
 *
 * <p>No levanta contexto Spring: el validador recibe los valores por constructor,
 * igual que hace {@code @Value} al arrancar con el perfil {@code prod} y {@code staging}.
 */
class DeploymentConfigValidatorTest {

    @Test
    void acceptsCompleteConfiguration() {
        assertThatCode(() -> new DeploymentConfigValidator(
                "https://app.bodegatech.com", "bodegatech-prod-uploads",
                "https://cdn.bodegatech.com"))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankCorsOrigins(String origins) {
        assertThatThrownBy(() -> new DeploymentConfigValidator(origins, "bucket", "https://cdn.test"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CORS_ALLOWED_ORIGINS");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankBucketName(String bucket) {
        assertThatThrownBy(() -> new DeploymentConfigValidator("https://app.test", bucket, "https://cdn.test"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AWS_S3_BUCKET_NAME");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankPublicUrl(String publicUrl) {
        assertThatThrownBy(() -> new DeploymentConfigValidator("https://app.test", "bucket", publicUrl))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AWS_S3_PUBLIC_URL");
    }
}

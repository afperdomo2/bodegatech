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

    private static final String CORS = "https://app.bodegatech.com";
    private static final String BUCKET = "bodegatech-prod-uploads";
    private static final String PUBLIC_URL = "https://cdn.bodegatech.com";
    private static final String DB_URL = "jdbc:postgresql://db:5432/bodegatech";
    private static final String DB_USER = "bodegatech";
    private static final String DB_PASSWORD = "db-secret";
    private static final String API_KEY = "prod-api-key";
    private static final String REMEMBER_ME_KEY = "prod-remember-me-key";

    private static DeploymentConfigValidator validator(
            String cors, String bucket, String publicUrl,
            String dbUrl, String dbUser, String dbPassword,
            String apiKey, String rememberMeKey) {
        return new DeploymentConfigValidator(
                cors, bucket, publicUrl, dbUrl, dbUser, dbPassword, apiKey, rememberMeKey);
    }

    private static DeploymentConfigValidator validValidator() {
        return validator(CORS, BUCKET, PUBLIC_URL, DB_URL, DB_USER, DB_PASSWORD, API_KEY, REMEMBER_ME_KEY);
    }

    @Test
    void acceptsCompleteConfiguration() {
        assertThatCode(DeploymentConfigValidatorTest::validValidator)
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankCorsOrigins(String origins) {
        assertThatThrownBy(() -> validator(
                origins, BUCKET, PUBLIC_URL, DB_URL, DB_USER, DB_PASSWORD, API_KEY, REMEMBER_ME_KEY))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CORS_ALLOWED_ORIGINS");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankBucketName(String bucket) {
        assertThatThrownBy(() -> validator(
                CORS, bucket, PUBLIC_URL, DB_URL, DB_USER, DB_PASSWORD, API_KEY, REMEMBER_ME_KEY))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AWS_S3_BUCKET_NAME");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankPublicUrl(String publicUrl) {
        assertThatThrownBy(() -> validator(
                CORS, BUCKET, publicUrl, DB_URL, DB_USER, DB_PASSWORD, API_KEY, REMEMBER_ME_KEY))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AWS_S3_PUBLIC_URL");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankDbUrl(String dbUrl) {
        assertThatThrownBy(() -> validator(
                CORS, BUCKET, PUBLIC_URL, dbUrl, DB_USER, DB_PASSWORD, API_KEY, REMEMBER_ME_KEY))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DB_URL");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankDbUser(String dbUser) {
        assertThatThrownBy(() -> validator(
                CORS, BUCKET, PUBLIC_URL, DB_URL, dbUser, DB_PASSWORD, API_KEY, REMEMBER_ME_KEY))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DB_USER");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankDbPassword(String dbPassword) {
        assertThatThrownBy(() -> validator(
                CORS, BUCKET, PUBLIC_URL, DB_URL, DB_USER, dbPassword, API_KEY, REMEMBER_ME_KEY))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DB_PASSWORD");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankApiKey(String apiKey) {
        assertThatThrownBy(() -> validator(
                CORS, BUCKET, PUBLIC_URL, DB_URL, DB_USER, DB_PASSWORD, apiKey, REMEMBER_ME_KEY))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("API_KEY");
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev-only-internal-api-key-change-me"})
    void rejectsDevelopmentApiKey(String apiKey) {
        assertThatThrownBy(() -> validator(
                CORS, BUCKET, PUBLIC_URL, DB_URL, DB_USER, DB_PASSWORD, apiKey, REMEMBER_ME_KEY))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("API_KEY")
                .hasMessageContaining("desarrollo");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsBlankRememberMeKey(String rememberMeKey) {
        assertThatThrownBy(() -> validator(
                CORS, BUCKET, PUBLIC_URL, DB_URL, DB_USER, DB_PASSWORD, API_KEY, rememberMeKey))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("REMEMBER_ME_KEY");
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev-only-remember-me-key-change-in-production"})
    void rejectsDevelopmentRememberMeKey(String rememberMeKey) {
        assertThatThrownBy(() -> validator(
                CORS, BUCKET, PUBLIC_URL, DB_URL, DB_USER, DB_PASSWORD, API_KEY, rememberMeKey))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("REMEMBER_ME_KEY")
                .hasMessageContaining("desarrollo");
    }

    @ParameterizedTest
    @ValueSource(strings = {"${CORS_ALLOWED_ORIGINS}"})
    void rejectsUnresolvedCorsPlaceholder(String origins) {
        assertThatThrownBy(() -> validator(
                origins, BUCKET, PUBLIC_URL, DB_URL, DB_USER, DB_PASSWORD, API_KEY, REMEMBER_ME_KEY))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CORS_ALLOWED_ORIGINS");
    }

    @ParameterizedTest
    @ValueSource(strings = {"${REMEMBER_ME_KEY}"})
    void rejectsUnresolvedRememberMePlaceholder(String rememberMeKey) {
        assertThatThrownBy(() -> validator(
                CORS, BUCKET, PUBLIC_URL, DB_URL, DB_USER, DB_PASSWORD, API_KEY, rememberMeKey))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("REMEMBER_ME_KEY");
    }
}

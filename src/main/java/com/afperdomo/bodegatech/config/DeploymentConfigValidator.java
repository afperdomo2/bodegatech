package com.afperdomo.bodegatech.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Valida al arrancar la configuración obligatoria de los perfiles desplegados
 * ({@code prod} y {@code staging}).
 *
 * <p>Spring Binding deja los placeholders sin resolver como texto literal
 * ({@code "${CORS_ALLOWED_ORIGINS}"}), así que sin esta comprobación un despliegue
 * incompleto arrancaría con CORS, URLs de S3 o credenciales de base de datos
 * inservibles. Al inyectar por {@code @Value} la variable inexistente falla en el
 * arranque, y si llega vacía se rechaza aquí.
 *
 * <p>También rechaza los placeholders de desarrollo ({@code dev-only-*}) para que
 * una clave local no se promocione a producción por accidente.
 */
@Slf4j
@Component
@Profile({"prod", "staging"})
public class DeploymentConfigValidator {

    private static final String MISSING = "Configuración de despliegue incompleta: define %s con un valor no vacío";
    private static final String DEV_PLACEHOLDER = "Configuración de despliegue insegura: %s conserva un valor de desarrollo";
    private static final String DEV_PREFIX = "dev-only-";

    DeploymentConfigValidator(
            @Value("${app.cors.allowed-origins}") String allowedOrigins,
            @Value("${app.aws.s3.bucket-name}") String bucketName,
            @Value("${app.aws.s3.public-url}") String publicUrl,
            @Value("${DB_URL:}") String dbUrl,
            @Value("${DB_USER:}") String dbUser,
            @Value("${DB_PASSWORD:}") String dbPassword,
            @Value("${app.api-key}") String apiKey,
            @Value("${app.security.remember-me-key}") String rememberMeKey) {
        requireText(allowedOrigins, "CORS_ALLOWED_ORIGINS");
        requireText(bucketName, "AWS_S3_BUCKET_NAME");
        requireText(publicUrl, "AWS_S3_PUBLIC_URL");
        requireText(dbUrl, "DB_URL");
        requireText(dbUser, "DB_USER");
        requireText(dbPassword, "DB_PASSWORD");
        requireText(apiKey, "API_KEY");
        rejectDevPlaceholder(apiKey, "API_KEY");
        requireText(rememberMeKey, "REMEMBER_ME_KEY");
        rejectDevPlaceholder(rememberMeKey, "REMEMBER_ME_KEY");
        log.debug("Configuración de despliegue validada: base de datos, CORS, S3 y secretos");
    }

    private static void requireText(String value, String envVariable) {
        boolean unresolvedPlaceholder = value != null
                && value.startsWith("${")
                && value.endsWith("}");
        if (value == null || value.isBlank() || unresolvedPlaceholder) {
            throw new IllegalStateException(MISSING.formatted(envVariable));
        }
    }

    private static void rejectDevPlaceholder(String value, String envVariable) {
        if (value != null && value.startsWith(DEV_PREFIX)) {
            throw new IllegalStateException(DEV_PLACEHOLDER.formatted(envVariable));
        }
    }
}

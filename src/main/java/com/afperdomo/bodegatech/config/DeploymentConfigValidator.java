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
 * incompleto arrancaría con CORS y URLs de S3 inservibles. Al inyectar por
 * {@code @Value} la variable inexistente falla en el arranque, y si llega vacía
 * se rechaza aquí.
 */
@Slf4j
@Component
@Profile({"prod", "staging"})
public class DeploymentConfigValidator {

    private static final String MISSING = "Configuración de despliegue incompleta: define %s con un valor no vacío";

    DeploymentConfigValidator(
            @Value("${app.cors.allowed-origins}") String allowedOrigins,
            @Value("${app.aws.s3.bucket-name}") String bucketName,
            @Value("${app.aws.s3.public-url}") String publicUrl) {
        requireText(allowedOrigins, "CORS_ALLOWED_ORIGINS");
        requireText(bucketName, "AWS_S3_BUCKET_NAME");
        requireText(publicUrl, "AWS_S3_PUBLIC_URL");
        log.debug("Configuración de despliegue validada: CORS, bucket y URL pública de S3");
    }

    private static void requireText(String value, String envVariable) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(MISSING.formatted(envVariable));
        }
    }
}

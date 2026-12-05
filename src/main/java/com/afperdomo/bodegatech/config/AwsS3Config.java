package com.afperdomo.bodegatech.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.time.Duration;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class AwsS3Config {

    /** Tope total de una llamada a S3, incluidos los reintentos del SDK. */
    private static final Duration API_CALL_TIMEOUT = Duration.ofSeconds(10);

    /** Tope de cada intento individual; deja margen para un reintento. */
    private static final Duration API_CALL_ATTEMPT_TIMEOUT = Duration.ofSeconds(5);

    private final AwsProperties awsProperties;

    @Bean
    public S3Client s3Client() {
        log.info("Inicializando S3Client con región: {}", awsProperties.getRegion());

        return S3Client.builder()
                .region(Region.of(awsProperties.getRegion()))
                .credentialsProvider(credentialsProvider())
                .overrideConfiguration(clientOverrideConfiguration())
                .build();
    }

    @Bean
    public S3Presigner s3Presigner() {
        log.info("Inicializando S3Presigner con región: {}", awsProperties.getRegion());

        return S3Presigner.builder()
                .region(Region.of(awsProperties.getRegion()))
                .credentialsProvider(credentialsProvider())
                .build();
    }

    /**
     * Timeouts explícitos del cliente S3 para que una llamada lenta no retenga el hilo
     * de la petición más allá de {@link #API_CALL_TIMEOUT}.
     */
    ClientOverrideConfiguration clientOverrideConfiguration() {
        return ClientOverrideConfiguration.builder()
                .apiCallTimeout(API_CALL_TIMEOUT)
                .apiCallAttemptTimeout(API_CALL_ATTEMPT_TIMEOUT)
                .build();
    }

    /**
     * Elige el proveedor de credenciales de AWS.
     *
     * <p>Usa claves estáticas solo si existen ambas variables; si no, delega en la
     * cadena por defecto del SDK (rol IAM de la instancia, ECS/EKS, perfil local).
     * Así un despliegue en AWS no necesita secretos de larga duración.
     *
     * @return proveedor estático si hay claves, cadena por defecto en caso contrario
     */
    AwsCredentialsProvider credentialsProvider() {
        if (StringUtils.hasText(awsProperties.getAccessKeyId())
                && StringUtils.hasText(awsProperties.getSecretAccessKey())) {
            log.info("S3: usando credenciales estáticas de AWS_ACCESS_KEY_ID/AWS_SECRET_ACCESS_KEY");
            return StaticCredentialsProvider.create(AwsBasicCredentials.create(
                    awsProperties.getAccessKeyId(),
                    awsProperties.getSecretAccessKey()));
        }

        log.info("S3: usando la cadena de credenciales por defecto de AWS (rol IAM, perfil o entorno)");
        return DefaultCredentialsProvider.create();
    }
}

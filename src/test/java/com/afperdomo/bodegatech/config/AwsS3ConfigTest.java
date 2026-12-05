package com.afperdomo.bodegatech.config;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitarios de {@link AwsS3Config}: selección del proveedor de credenciales.
 *
 * <p>No se construyen los clientes S3 para no depender de red ni del entorno de AWS;
 * solo se verifica qué proveedor se elige según las variables configuradas.
 */
class AwsS3ConfigTest {

    @Test
    void usesStaticCredentialsWhenBothKeysArePresent() {
        AwsS3Config config = new AwsS3Config(properties("clave-acceso", "clave-secreta"));

        assertThat(config.credentialsProvider()).isInstanceOf(StaticCredentialsProvider.class);
    }

    @Test
    void usesDefaultChainWhenKeysAreMissing() {
        AwsS3Config config = new AwsS3Config(properties(null, null));

        assertThat(config.credentialsProvider()).isInstanceOf(DefaultCredentialsProvider.class);
    }

    @Test
    void usesDefaultChainWhenOnlyOneKeyIsPresent() {
        AwsS3Config config = new AwsS3Config(properties("clave-acceso", "  "));

        assertThat(config.credentialsProvider()).isInstanceOf(DefaultCredentialsProvider.class);
    }

    @Test
    void usesDefaultChainWhenKeysAreBlank() {
        AwsS3Config config = new AwsS3Config(properties("  ", "  "));

        assertThat(config.credentialsProvider()).isInstanceOf(DefaultCredentialsProvider.class);
    }

    @Test
    void clientOverrideConfigurationSetsExplicitTimeouts() {
        AwsS3Config config = new AwsS3Config(properties(null, null));

        ClientOverrideConfiguration override = config.clientOverrideConfiguration();

        assertThat(override.apiCallTimeout()).contains(Duration.ofSeconds(10));
        assertThat(override.apiCallAttemptTimeout()).contains(Duration.ofSeconds(5));
    }

    private static AwsProperties properties(String accessKeyId, String secretAccessKey) {
        AwsProperties.S3Properties s3 = new AwsProperties.S3Properties();
        s3.setBucketName("bodegatech-test");
        s3.setPublicUrl("https://cdn.test");
        s3.setPresignedUrlExpirationMinutes(15);

        AwsProperties properties = new AwsProperties();
        properties.setRegion("us-east-2");
        properties.setAccessKeyId(accessKeyId);
        properties.setSecretAccessKey(secretAccessKey);
        properties.setS3(s3);
        return properties;
    }
}

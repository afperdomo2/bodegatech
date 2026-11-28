package com.afperdomo.bodegatech.common.util;

import com.afperdomo.bodegatech.config.AwsProperties;
import com.afperdomo.bodegatech.module.product.dto.PresignedUrlDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.net.URI;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios de {@link S3PresignedUrlGenerator}.
 * El presigner de AWS se sustituye por un mock; el resto es lógica propia.
 */
@ExtendWith(MockitoExtension.class)
class S3PresignedUrlGeneratorTest {

    private static final String BUCKET = "bodegatech-uploads";

    @Mock
    private S3Presigner s3Presigner;

    @Mock
    private PresignedPutObjectRequest presignedRequest;

    private AwsProperties awsProperties;
    private S3PresignedUrlGenerator generator;

    @BeforeEach
    void setUp() {
        AwsProperties.S3Properties s3 = new AwsProperties.S3Properties();
        s3.setBucketName(BUCKET);
        s3.setPublicUrl("https://cdn.test");
        s3.setPresignedUrlExpirationMinutes(15);

        awsProperties = new AwsProperties();
        awsProperties.setS3(s3);
        awsProperties.setRegion("us-east-2");

        generator = new S3PresignedUrlGenerator(s3Presigner, awsProperties);
    }

    @Test
    void generatePresignedUrlBuildsStandardFileKey() throws Exception {
        UUID productId = UUID.randomUUID();
        stubPresignedUrl();

        PresignedUrlDto dto = generator.generatePresignedUrl(productId, "foto.jpg");

        assertThat(dto.getImageId()).isNotNull();
        assertThat(dto.getFileName()).isEqualTo("foto.jpg");
        assertThat(dto.getFileKey())
                .isEqualTo("products/" + productId + "/img-" + dto.getImageId() + "-original.jpg");
        assertThat(dto.getUploadUrl()).isEqualTo("https://s3.test/presigned");
    }

    @Test
    void generatePresignedUrlLowercasesExtension() throws Exception {
        UUID productId = UUID.randomUUID();
        stubPresignedUrl();

        PresignedUrlDto dto = generator.generatePresignedUrl(productId, "FOTO.JPG");

        assertThat(dto.getFileKey()).endsWith("-original.jpg");
    }

    @Test
    void generatePresignedUrlFallsBackToPngWhenExtensionIsMissing() throws Exception {
        UUID productId = UUID.randomUUID();
        stubPresignedUrl();

        PresignedUrlDto dto = generator.generatePresignedUrl(productId, "foto-sin-extension");

        assertThat(dto.getFileKey()).endsWith("-original.png");
    }

    @Test
    void generatePresignedUrlKeepsLastExtensionForCompoundNames() throws Exception {
        UUID productId = UUID.randomUUID();
        stubPresignedUrl();

        PresignedUrlDto dto = generator.generatePresignedUrl(productId, "archivo.tar.gz");

        assertThat(dto.getFileKey()).endsWith("-original.gz");
    }

    @Test
    void generatePresignedUrlUsesConfiguredExpiration() throws Exception {
        stubPresignedUrl();
        ArgumentCaptor<PutObjectPresignRequest> captor = ArgumentCaptor.forClass(PutObjectPresignRequest.class);

        generator.generatePresignedUrl(UUID.randomUUID(), "foto.png");

        verify(s3Presigner).presignPutObject(captor.capture());
        PutObjectPresignRequest request = captor.getValue();
        assertThat(request.signatureDuration()).isEqualTo(Duration.ofMinutes(15));
        assertThat(request.putObjectRequest().bucket()).isEqualTo(BUCKET);
    }

    @Test
    void generatePresignedUrlFallsBackToFifteenMinutesWhenExpirationIsNull() throws Exception {
        awsProperties.getS3().setPresignedUrlExpirationMinutes(null);
        stubPresignedUrl();
        ArgumentCaptor<PutObjectPresignRequest> captor = ArgumentCaptor.forClass(PutObjectPresignRequest.class);

        generator.generatePresignedUrl(UUID.randomUUID(), "foto.png");

        verify(s3Presigner).presignPutObject(captor.capture());
        assertThat(captor.getValue().signatureDuration()).isEqualTo(Duration.ofMinutes(15));
    }

    private void stubPresignedUrl() throws Exception {
        when(presignedRequest.url()).thenReturn(URI.create("https://s3.test/presigned").toURL());
        when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(presignedRequest);
    }
}

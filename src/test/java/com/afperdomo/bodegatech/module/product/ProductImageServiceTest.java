package com.afperdomo.bodegatech.module.product;

import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.common.util.S3PresignedUrlGenerator;
import com.afperdomo.bodegatech.config.AwsProperties;
import com.afperdomo.bodegatech.module.product.dto.ConfirmImageItem;
import com.afperdomo.bodegatech.module.product.dto.ConfirmImagesRequest;
import com.afperdomo.bodegatech.module.product.dto.PresignedUrlDto;
import com.afperdomo.bodegatech.module.product.dto.ProcessedImageRequest;
import com.afperdomo.bodegatech.module.product.dto.response.ProductImageDto;
import com.afperdomo.bodegatech.module.product.entity.ImageStatus;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.product.entity.ProductImage;
import com.afperdomo.bodegatech.module.product.repository.ProductImageRepository;
import com.afperdomo.bodegatech.module.product.repository.ProductRepository;
import com.afperdomo.bodegatech.module.product.service.ProductImageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios de {@link ProductImageService}.
 * Repositorios, S3 y generador de URLs se sustituyen; {@link AwsProperties} es real.
 */
@ExtendWith(MockitoExtension.class)
class ProductImageServiceTest {

    private static final String PUBLIC_URL = "https://cdn.test";

    @Mock
    private ProductImageRepository productImageRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private S3PresignedUrlGenerator presignedUrlGenerator;

    @Mock
    private S3Client s3Client;

    private ProductImageService service;
    private Product product;
    private UUID productId;

    @BeforeEach
    void setUp() {
        AwsProperties.S3Properties s3 = new AwsProperties.S3Properties();
        s3.setBucketName("bodegatech-uploads");
        s3.setPublicUrl(PUBLIC_URL);
        AwsProperties awsProperties = new AwsProperties();
        awsProperties.setS3(s3);

        service = new ProductImageService(
                productImageRepository, productRepository, presignedUrlGenerator, s3Client, awsProperties);

        productId = UUID.randomUUID();
        product = Product.builder().name("Laptop").sku("LAP-XXX-0001").build();
        product.setId(productId);
    }

    // -------------------------------------------------------------------------
    // generatePresignedUrls
    // -------------------------------------------------------------------------

    @Test
    void generatePresignedUrlsReturnsOneUrlPerFileName() {
        when(productRepository.findByIdActive(productId)).thenReturn(Optional.of(product));
        when(presignedUrlGenerator.generatePresignedUrl(productId, "a.jpg"))
                .thenReturn(presigned("a.jpg"));
        when(presignedUrlGenerator.generatePresignedUrl(productId, "b.png"))
                .thenReturn(presigned("b.png"));

        List<PresignedUrlDto> result = service.generatePresignedUrls(productId, List.of("a.jpg", "b.png"));

        assertThat(result).extracting(PresignedUrlDto::getFileName).containsExactly("a.jpg", "b.png");
        verify(presignedUrlGenerator, times(2)).generatePresignedUrl(any(), any());
    }

    @Test
    void generatePresignedUrlsWithMissingProductThrows() {
        when(productRepository.findByIdActive(productId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.generatePresignedUrls(productId, List.of("a.jpg")))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(presignedUrlGenerator, never()).generatePresignedUrl(any(), any());
    }

    @Test
    void generatePresignedUrlsWithEmptyListReturnsEmptyWithoutCallingGenerator() {
        when(productRepository.findByIdActive(productId)).thenReturn(Optional.of(product));

        List<PresignedUrlDto> result = service.generatePresignedUrls(productId, List.of());

        assertThat(result).isEmpty();
        verify(presignedUrlGenerator, never()).generatePresignedUrl(any(), any());
    }

    // -------------------------------------------------------------------------
    // confirmImages
    // -------------------------------------------------------------------------

    @Test
    void confirmImagesPersistsNewImageUsingProvidedId() {
        UUID imageId = UUID.randomUUID();
        when(productRepository.findByIdActive(productId)).thenReturn(Optional.of(product));
        when(productImageRepository.findByProductIdAndFileKeyIn(productId, List.of("key.jpg")))
                .thenReturn(List.of());
        when(productImageRepository.saveAll(any()))
                .thenAnswer(invocation -> toList(invocation.getArgument(0)));

        List<ProductImageDto> result = service.confirmImages(productId, confirmRequest(imageId, "key.jpg"));

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().getId()).isEqualTo(imageId);
        assertThat(result.getFirst().getUrl()).isEqualTo(PUBLIC_URL + "/key.jpg");
        assertThat(result.getFirst().getThumbnailUrl()).isNull();
        assertThat(result.getFirst().getMediumUrl()).isNull();
        assertThat(result.getFirst().getIsMain()).isFalse();
    }

    @Test
    void confirmImagesSkipsDuplicatedFileKey() {
        when(productRepository.findByIdActive(productId)).thenReturn(Optional.of(product));
        ProductImage existing = image("key.jpg", null, null);
        when(productImageRepository.findByProductIdAndFileKeyIn(productId, List.of("key.jpg")))
                .thenReturn(List.of(existing));

        List<ProductImageDto> result =
                service.confirmImages(productId, confirmRequest(UUID.randomUUID(), "key.jpg"));

        assertThat(result).isEmpty();
        verify(productImageRepository, never()).saveAll(any());
    }

    @Test
    void confirmImagesWithMissingProductThrows() {
        when(productRepository.findByIdActive(productId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirmImages(productId, confirmRequest(UUID.randomUUID(), "key.jpg")))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(productImageRepository, never()).saveAll(any());
    }

    @Test
    void confirmImagesKeepsOnlyNonDuplicatedItems() {
        UUID newImageId = UUID.randomUUID();
        when(productRepository.findByIdActive(productId)).thenReturn(Optional.of(product));
        ProductImage existing = image("dup.jpg", null, null);
        when(productImageRepository.findByProductIdAndFileKeyIn(productId, List.of("dup.jpg", "new.jpg")))
                .thenReturn(List.of(existing));
        when(productImageRepository.saveAll(any()))
                .thenAnswer(invocation -> toList(invocation.getArgument(0)));

        ConfirmImagesRequest request = ConfirmImagesRequest.builder()
                .items(List.of(
                        new ConfirmImageItem(UUID.randomUUID(), "dup.jpg"),
                        new ConfirmImageItem(newImageId, "new.jpg")))
                .build();

        List<ProductImageDto> result = service.confirmImages(productId, request);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().getId()).isEqualTo(newImageId);
    }

    // -------------------------------------------------------------------------
    // setMainImage
    // -------------------------------------------------------------------------

    @Test
    void setMainImageUpdatesImageAndProduct() {
        UUID imageId = UUID.randomUUID();
        ProductImage image = image("key.jpg", "thumb.jpg", "medium.jpg");
        image.setId(imageId);

        when(productImageRepository.findByIdAndProductId(imageId, productId)).thenReturn(Optional.of(image));

        service.setMainImage(productId, imageId);

        assertThat(image.getIsMain()).isTrue();
        assertThat(product.getMainImageKey()).isEqualTo("thumb.jpg");
        verify(productImageRepository).setAllImagesNotMain(productId, imageId);
        verify(productImageRepository).save(image);
        verify(productRepository).save(product);
    }

    @Test
    void setMainImageWithUnprocessedImageThrows() {
        UUID imageId = UUID.randomUUID();
        ProductImage image = image("key.jpg", null, null);
        image.setId(imageId);

        when(productImageRepository.findByIdAndProductId(imageId, productId)).thenReturn(Optional.of(image));

        assertThatThrownBy(() -> service.setMainImage(productId, imageId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("procesada");
        verify(productImageRepository, never()).save(any());
    }

    @Test
    void setMainImageWithMissingImageThrows() {
        UUID imageId = UUID.randomUUID();
        when(productImageRepository.findByIdAndProductId(imageId, productId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.setMainImage(productId, imageId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // -------------------------------------------------------------------------
    // deleteAllImagesFromS3
    // -------------------------------------------------------------------------

    @Test
    void deleteAllImagesFromS3DeletesListedObjects() {
        when(s3Client.listObjectsV2(any(ListObjectsV2Request.class)))
                .thenReturn(response(List.of("a.jpg", "b.jpg"), false, null));

        service.deleteAllImagesFromS3(productId);

        ArgumentCaptor<DeleteObjectsRequest> captor = ArgumentCaptor.forClass(DeleteObjectsRequest.class);
        verify(s3Client).deleteObjects(captor.capture());
        assertThat(captor.getValue().delete().objects())
                .extracting(ObjectIdentifier::key)
                .containsExactly("a.jpg", "b.jpg");
    }

    @Test
    void deleteAllImagesFromS3DoesNothingWhenPrefixIsEmpty() {
        when(s3Client.listObjectsV2(any(ListObjectsV2Request.class)))
                .thenReturn(response(List.of(), false, null));

        service.deleteAllImagesFromS3(productId);

        verify(s3Client, never()).deleteObjects(any(DeleteObjectsRequest.class));
    }

    @Test
    void deleteAllImagesFromS3FollowsContinuationToken() {
        when(s3Client.listObjectsV2(any(ListObjectsV2Request.class)))
                .thenReturn(
                        response(List.of("a.jpg"), true, "token-2"),
                        response(List.of("b.jpg"), false, null));

        service.deleteAllImagesFromS3(productId);

        ArgumentCaptor<ListObjectsV2Request> captor = ArgumentCaptor.forClass(ListObjectsV2Request.class);
        verify(s3Client, times(2)).listObjectsV2(captor.capture());
        assertThat(captor.getAllValues().get(0).continuationToken()).isNull();
        assertThat(captor.getAllValues().get(1).continuationToken()).isEqualTo("token-2");

        ArgumentCaptor<DeleteObjectsRequest> deleteCaptor = ArgumentCaptor.forClass(DeleteObjectsRequest.class);
        verify(s3Client).deleteObjects(deleteCaptor.capture());
        assertThat(deleteCaptor.getValue().delete().objects()).hasSize(2);
    }

    @Test
    void deleteAllImagesFromS3SwallowsS3Errors() {
        when(s3Client.listObjectsV2(any(ListObjectsV2Request.class)))
                .thenThrow(S3Exception.builder().message("boom").build());

        assertThatCode(() -> service.deleteAllImagesFromS3(productId)).doesNotThrowAnyException();
    }

    // -------------------------------------------------------------------------
    // deleteImage
    // -------------------------------------------------------------------------

    @Test
    void deleteImageRemovesKeysAndClearsMainImage() {
        UUID imageId = UUID.randomUUID();
        ProductImage image = image("key.jpg", "thumb.jpg", "medium.jpg");
        image.setId(imageId);
        product.setMainImageKey("thumb.jpg");

        when(productImageRepository.findByIdAndProductId(imageId, productId)).thenReturn(Optional.of(image));

        service.deleteImage(productId, imageId);

        assertThat(product.getMainImageKey()).isNull();
        verify(productRepository).save(product);
        verify(productImageRepository).delete(image);

        ArgumentCaptor<DeleteObjectsRequest> captor = ArgumentCaptor.forClass(DeleteObjectsRequest.class);
        verify(s3Client).deleteObjects(captor.capture());
        assertThat(captor.getValue().delete().objects())
                .extracting(ObjectIdentifier::key)
                .containsExactly("key.jpg", "thumb.jpg", "medium.jpg");
    }

    @Test
    void deleteImageKeepsMainImageWhenItIsAnotherImage() {
        UUID imageId = UUID.randomUUID();
        ProductImage image = image("key.jpg", "thumb.jpg", "medium.jpg");
        image.setId(imageId);
        product.setMainImageKey("otra-thumb.jpg");

        when(productImageRepository.findByIdAndProductId(imageId, productId)).thenReturn(Optional.of(image));

        service.deleteImage(productId, imageId);

        assertThat(product.getMainImageKey()).isEqualTo("otra-thumb.jpg");
        verify(productRepository, never()).save(any());
        verify(productImageRepository).delete(image);
    }

    @Test
    void deleteImageIgnoresNullVariantKeys() {
        UUID imageId = UUID.randomUUID();
        ProductImage image = image("key.jpg", null, null);
        image.setId(imageId);
        product.setMainImageKey(null);

        when(productImageRepository.findByIdAndProductId(imageId, productId)).thenReturn(Optional.of(image));

        service.deleteImage(productId, imageId);

        ArgumentCaptor<DeleteObjectsRequest> captor = ArgumentCaptor.forClass(DeleteObjectsRequest.class);
        verify(s3Client).deleteObjects(captor.capture());
        assertThat(captor.getValue().delete().objects()).hasSize(1);
    }

    @Test
    void deleteImageWithMissingImageThrows() {
        UUID imageId = UUID.randomUUID();
        when(productImageRepository.findByIdAndProductId(imageId, productId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteImage(productId, imageId))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(s3Client, never()).deleteObjects(any(DeleteObjectsRequest.class));
    }

    // -------------------------------------------------------------------------
    // getProductImages / markAsProcessed
    // -------------------------------------------------------------------------

    @Test
    void getProductImagesMapsPublicUrls() {
        ProductImage withVariants = image("key.jpg", "thumb.jpg", "medium.jpg");
        ProductImage originalOnly = image("other.jpg", null, null);

        when(productRepository.findByIdActive(productId)).thenReturn(Optional.of(product));
        when(productImageRepository.findByProductIdAndStatusOrderByCreatedAtAsc(productId, ImageStatus.READY))
                .thenReturn(List.of(withVariants, originalOnly));

        List<ProductImageDto> result = service.getProductImages(productId);

        assertThat(result).hasSize(2);
        assertThat(result.get(0))
                .extracting(ProductImageDto::getUrl, ProductImageDto::getThumbnailUrl, ProductImageDto::getMediumUrl)
                .containsExactly(PUBLIC_URL + "/key.jpg", PUBLIC_URL + "/thumb.jpg", PUBLIC_URL + "/medium.jpg");
        assertThat(result.get(1).getThumbnailUrl()).isNull();
        assertThat(result.get(1).getMediumUrl()).isNull();
    }

    @Test
    void getProductImagesWithMissingProductThrows() {
        when(productRepository.findByIdActive(productId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getProductImages(productId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void markAsProcessedUpdatesKeysAndStatus() {
        UUID imageId = UUID.randomUUID();
        ProductImage image = image("key.jpg", null, null);
        image.setId(imageId);

        when(productImageRepository.findById(imageId)).thenReturn(Optional.of(image));

        service.markAsProcessed(imageId, new ProcessedImageRequest("thumb.jpg", "medium.jpg"));

        assertThat(image.getThumbnailKey()).isEqualTo("thumb.jpg");
        assertThat(image.getMediumKey()).isEqualTo("medium.jpg");
        assertThat(image.getStatus()).isEqualTo(ImageStatus.READY);
        verify(productImageRepository).save(image);
    }

    @Test
    void markAsProcessedWithMissingImageThrows() {
        UUID imageId = UUID.randomUUID();
        when(productImageRepository.findById(imageId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markAsProcessed(imageId, new ProcessedImageRequest("t", "m")))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(productImageRepository, never()).save(any());
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static <T> List<T> toList(Iterable<T> iterable) {
        java.util.List<T> values = new java.util.ArrayList<>();
        iterable.forEach(values::add);
        return values;
    }

    private ProductImage image(String fileKey, String thumbnailKey, String mediumKey) {
        return ProductImage.builder()
                .product(product)
                .fileKey(fileKey)
                .thumbnailKey(thumbnailKey)
                .mediumKey(mediumKey)
                .build();
    }

    private PresignedUrlDto presigned(String fileName) {
        return PresignedUrlDto.builder()
                .imageId(UUID.randomUUID())
                .fileName(fileName)
                .fileKey("products/" + productId + "/" + fileName)
                .uploadUrl("https://s3.test/upload")
                .build();
    }

    private ConfirmImagesRequest confirmRequest(UUID imageId, String fileKey) {
        return ConfirmImagesRequest.builder()
                .items(List.of(new ConfirmImageItem(imageId, fileKey)))
                .build();
    }

    private ListObjectsV2Response response(List<String> keys, boolean truncated, String nextToken) {
        List<S3Object> contents = keys.stream()
                .map(key -> S3Object.builder().key(key).build())
                .toList();
        return ListObjectsV2Response.builder()
                .contents(contents)
                .isTruncated(truncated)
                .nextContinuationToken(nextToken)
                .build();
    }
}

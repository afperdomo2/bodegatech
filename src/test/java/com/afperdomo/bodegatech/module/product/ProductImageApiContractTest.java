package com.afperdomo.bodegatech.module.product;

import com.afperdomo.bodegatech.module.product.controller.ProductImageController;
import com.afperdomo.bodegatech.module.product.dto.PresignedUrlDto;
import com.afperdomo.bodegatech.module.product.dto.response.ProductImageDto;
import com.afperdomo.bodegatech.module.product.service.ProductImageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de contrato HTTP de {@link ProductImageController}.
 */
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(controllers = ProductImageController.class, properties = "app.api-key=test-api-key")
class ProductImageApiContractTest {

    private static final String BASE_PATH = "/api/products/{productId}/images";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductImageService productImageService;

    @Test
    void generatePresignedUrlsReturnsCreatedEnvelope() throws Exception {
        UUID productId = UUID.randomUUID();
        PresignedUrlDto dto = PresignedUrlDto.builder()
                .imageId(UUID.randomUUID())
                .fileName("foto.jpg")
                .fileKey("products/" + productId + "/img-original.jpg")
                .uploadUrl("https://s3.test/upload")
                .build();

        when(productImageService.generatePresignedUrls(eq(productId), anyList()))
                .thenReturn(List.of(dto));

        mockMvc.perform(post(BASE_PATH + "/presigned", productId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fileNames": ["foto.jpg"]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("URLs pre-firmadas generadas exitosamente"))
                .andExpect(jsonPath("$.data[0].fileName").value("foto.jpg"))
                .andExpect(jsonPath("$.data[0].uploadUrl").value("https://s3.test/upload"));
    }

    @Test
    void confirmImagesReturnsOkEnvelope() throws Exception {
        UUID productId = UUID.randomUUID();
        UUID imageId = UUID.randomUUID();
        ProductImageDto dto = ProductImageDto.builder()
                .id(imageId)
                .url("https://cdn.test/key.jpg")
                .isMain(false)
                .build();

        when(productImageService.confirmImages(eq(productId), any()))
                .thenReturn(List.of(dto));

        mockMvc.perform(post(BASE_PATH + "/confirm", productId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "items": [
                                    {"imageId": "%s", "fileKey": "products/%s/key.jpg"}
                                  ]
                                }
                                """.formatted(imageId, productId)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Imágenes confirmadas exitosamente"))
                .andExpect(jsonPath("$.data[0].id").value(imageId.toString()))
                .andExpect(jsonPath("$.data[0].url").value("https://cdn.test/key.jpg"));
    }

    @Test
    void setMainImageReturnsNoContent() throws Exception {
        UUID productId = UUID.randomUUID();
        UUID imageId = UUID.randomUUID();

        mockMvc.perform(patch(BASE_PATH + "/{imageId}/set-main", productId, imageId))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(productImageService).setMainImage(productId, imageId);
    }

    @Test
    void getProductImagesReturnsList() throws Exception {
        UUID productId = UUID.randomUUID();
        UUID imageId = UUID.randomUUID();
        ProductImageDto dto = ProductImageDto.builder()
                .id(imageId)
                .url("https://cdn.test/key.jpg")
                .isMain(true)
                .build();
        when(productImageService.getProductImages(productId)).thenReturn(List.of(dto));

        mockMvc.perform(get(BASE_PATH, productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(imageId.toString()))
                .andExpect(jsonPath("$.data[0].url").value("https://cdn.test/key.jpg"));
    }

    @Test
    void deleteImageReturnsNoContent() throws Exception {
        UUID productId = UUID.randomUUID();
        UUID imageId = UUID.randomUUID();

        mockMvc.perform(delete(BASE_PATH + "/{imageId}", productId, imageId))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(productImageService).deleteImage(productId, imageId);
    }

    @Test
    void generatePresignedUrlsWithTooLongFileNameReturnsBadRequest() throws Exception {
        UUID productId = UUID.randomUUID();
        String body = """
                {"fileNames": ["%s.jpg"]}
                """.formatted("a".repeat(256));

        mockMvc.perform(post(BASE_PATH + "/presigned", productId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors").exists());

        verify(productImageService, never()).generatePresignedUrls(any(), anyList());
    }
}

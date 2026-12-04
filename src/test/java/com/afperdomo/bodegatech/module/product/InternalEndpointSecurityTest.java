package com.afperdomo.bodegatech.module.product;

import com.afperdomo.bodegatech.module.product.controller.LambdaCallbackController;
import com.afperdomo.bodegatech.module.product.dto.ProcessedImageRequest;
import com.afperdomo.bodegatech.module.product.service.ProductImageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de contrato HTTP del endpoint interno de Lambda.
 * Verifica que {@code ApiKeyInterceptor} y {@code WebConfig} estén realmente
 * registrados en el path correcto, algo que un test unitario no puede ver.
 */
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(controllers = LambdaCallbackController.class, properties = "app.api-key=test-api-key")
class InternalEndpointSecurityTest {

    private static final String API_KEY_HEADER = "X-Internal-Api-Key";
    private static final String API_KEY = "test-api-key";
    private static final String BODY = """
            {"thumbnailKey": "products/1/thumb.jpg", "mediumKey": "products/1/medium.jpg"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductImageService productImageService;

    @Test
    void requestWithoutApiKeyIsForbidden() throws Exception {
        UUID imageId = UUID.randomUUID();

        mockMvc.perform(patch("/api/product-images/{id}/processed", imageId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type")
                        .value("https://bodegatech.com/errors/invalid-api-key"));

        verifyNoInteractions(productImageService);
    }

    @Test
    void requestWithWrongApiKeyIsForbidden() throws Exception {
        UUID imageId = UUID.randomUUID();

        mockMvc.perform(patch("/api/product-images/{id}/processed", imageId)
                        .header(API_KEY_HEADER, "clave-incorrecta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isForbidden());

        verifyNoInteractions(productImageService);
    }

    @Test
    void requestWithCorrectApiKeyProcessesImage() throws Exception {
        UUID imageId = UUID.randomUUID();

        mockMvc.perform(patch("/api/product-images/{id}/processed", imageId)
                        .header(API_KEY_HEADER, API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(productImageService).markAsProcessed(eq(imageId), any(ProcessedImageRequest.class));
    }
}

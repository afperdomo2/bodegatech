package com.afperdomo.bodegatech.module.product;

import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.common.response.StatusStatsDto;
import com.afperdomo.bodegatech.module.product.controller.ProductController;
import com.afperdomo.bodegatech.module.product.dto.response.ProductDetail;
import com.afperdomo.bodegatech.module.product.dto.response.ProductDto;
import com.afperdomo.bodegatech.module.product.dto.response.ProductSummaryDto;
import com.afperdomo.bodegatech.module.product.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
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
 * Tests de contrato HTTP de {@link ProductController}.
 * Slice web con MockMvc: valida rutas, status, JSON, validación y ProblemDetail
 * sin base de datos ni servidor real.
 */
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(controllers = ProductController.class, properties = "app.api-key=test-api-key")
class ProductApiContractTest {

    private static final String BASE_PATH = "/api/products";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @Test
    void listProductsReturnsPagedEnvelope() throws Exception {
        UUID productId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        UUID unitId = UUID.randomUUID();

        ProductSummaryDto summary = ProductSummaryDto.builder()
                .id(productId)
                .name("Laptop Dell")
                .salePrice(new BigDecimal("1500.00"))
                .sku("LAP-ELE-4F2A")
                .categoryId(categoryId)
                .categoryName("Electrónica")
                .unitId(unitId)
                .isActive(true)
                .build();

        PageRequest pageable = PageRequest.of(0, 10);
        when(productService.findAllProducts(any(), eq(true), any()))
                .thenReturn(new PageImpl<>(List.of(summary), pageable, 1));

        mockMvc.perform(get(BASE_PATH)
                        .param("page", "1")
                        .param("size", "10")
                        .param("isActive", "true"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Productos obtenidos exitosamente"))
                .andExpect(jsonPath("$.data.items[0].name").value("Laptop Dell"))
                .andExpect(jsonPath("$.data.currentPage").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(10))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.totalPages").value(1))
                // El contrato expone isLast explícitamente (no "last").
                .andExpect(jsonPath("$.data.isLast").value(true))
                .andExpect(jsonPath("$.data.last").doesNotExist());
    }

    @Test
    void listProductsForwardsSearchTerm() throws Exception {
        PageRequest pageable = PageRequest.of(0, 10);
        when(productService.findAllProducts(any(), isNull(), eq("laptop")))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        mockMvc.perform(get(BASE_PATH).param("q", "laptop"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isEmpty());

        verify(productService).findAllProducts(any(), isNull(), eq("laptop"));
    }

    @Test
    void listProductsRejectsNonNumericPage() throws Exception {
        mockMvc.perform(get(BASE_PATH).param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/validation-error"))
                .andExpect(jsonPath("$.errors.page")
                        .value("Valor 'abc' inválido. Se esperaba un número entero"));
    }

    @Test
    void listProductsRejectsPageBelowOne() throws Exception {
        mockMvc.perform(get(BASE_PATH).param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.page").exists());
    }

    @Test
    void listProductsRejectsSizeOutOfRange() throws Exception {
        mockMvc.perform(get(BASE_PATH).param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.size").exists());

        mockMvc.perform(get(BASE_PATH).param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.size").exists());
    }

    @Test
    void listProductsRejectsUnknownSortField() throws Exception {
        mockMvc.perform(get(BASE_PATH).param("sortBy", "bogus"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.sortBy")
                        .value("El parámetro 'sortBy' debe ser uno de: createdAt, name, salePrice"));
    }

    @Test
    void listProductsRejectsUnknownDirection() throws Exception {
        mockMvc.perform(get(BASE_PATH).param("direction", "sideways"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.direction")
                        .value("Valor 'sideways' inválido. Se esperaba uno de: ASC, DESC"));
    }

    @Test
    void listProductsAcceptsLowercaseDirection() throws Exception {
        when(productService.findAllProducts(any(), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        mockMvc.perform(get(BASE_PATH).param("direction", "asc"))
                .andExpect(status().isOk());
    }

    @Test
    void createProductReturnsCreatedEnvelope() throws Exception {
        UUID productId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        UUID unitId = UUID.randomUUID();

        ProductDto created = ProductDto.builder()
                .id(productId)
                .name("Laptop Dell")
                .salePrice(new BigDecimal("1500.00"))
                .sku("LAP-ELE-4F2A")
                .categoryId(categoryId)
                .unitId(unitId)
                .isActive(true)
                .build();
        when(productService.createProduct(any())).thenReturn(created);

        String body = """
                {
                  "name": "Laptop Dell",
                  "salePrice": 1500.00,
                  "costPrice": 800.00,
                  "categoryId": "%s",
                  "unitId": "%s"
                }
                """.formatted(categoryId, unitId);

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Producto creado exitosamente"))
                .andExpect(jsonPath("$.data.id").value(productId.toString()))
                .andExpect(jsonPath("$.data.sku").value("LAP-ELE-4F2A"));
    }

    @Test
    void createProductWithInvalidBodyReturnsProblemDetail() throws Exception {
        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/validation-error"))
                .andExpect(jsonPath("$.title").value("Errores de validación"))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.salePrice").exists())
                .andExpect(jsonPath("$.errors.categoryId").exists());
    }

    @Test
    void createProductWithWrongJsonTypeReturnsTypedError() throws Exception {
        String body = """
                {
                  "name": "Laptop Dell",
                  "salePrice": "no-es-un-numero",
                  "costPrice": 800.00,
                  "categoryId": "%s",
                  "unitId": "%s"
                }
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.type").value("Valor 'no-es-un-numero' inválido. un número decimal"));
    }

    @Test
    void getProductByIdWithUnknownIdReturnsNotFound() throws Exception {
        UUID productId = UUID.randomUUID();
        when(productService.findProductById(productId))
                .thenThrow(new ResourceNotFoundException("Producto", productId));

        mockMvc.perform(get(BASE_PATH + "/{id}", productId))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/not-found"))
                .andExpect(jsonPath("$.title").value("Recurso no encontrado"))
                .andExpect(jsonPath("$.instance").value(BASE_PATH + "/" + productId))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void deleteProductReturnsNoContent() throws Exception {
        UUID productId = UUID.randomUUID();

        mockMvc.perform(delete(BASE_PATH + "/{id}", productId))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(productService).deleteProduct(productId);
    }

    @Test
    void getProductReturnsDetail() throws Exception {
        UUID productId = UUID.randomUUID();
        ProductDetail detail = ProductDetail.builder()
                .id(productId)
                .name("Laptop Dell")
                .sku("LAP-ELE-4F2A")
                .salePrice(new BigDecimal("1500.00"))
                .isActive(true)
                .images(List.of())
                .build();
        when(productService.findProductById(productId)).thenReturn(detail);

        mockMvc.perform(get(BASE_PATH + "/{id}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(productId.toString()))
                .andExpect(jsonPath("$.data.name").value("Laptop Dell"))
                .andExpect(jsonPath("$.data.sku").value("LAP-ELE-4F2A"));
    }

    @Test
    void updateProductReturnsUpdatedProduct() throws Exception {
        UUID productId = UUID.randomUUID();
        ProductDto updated = ProductDto.builder()
                .id(productId)
                .name("Laptop Dell Pro")
                .sku("LAP-ELE-7C4D")
                .salePrice(new BigDecimal("1800.00"))
                .isActive(true)
                .build();
        when(productService.updateProduct(eq(productId), any())).thenReturn(updated);

        mockMvc.perform(patch(BASE_PATH + "/{id}", productId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Laptop Dell Pro", "salePrice": 1800.00}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Producto actualizado exitosamente"))
                .andExpect(jsonPath("$.data.name").value("Laptop Dell Pro"));
    }

    @Test
    void getProductStatsReturnsCounts() throws Exception {
        when(productService.getStats()).thenReturn(StatusStatsDto.builder()
                .total(10)
                .active(8)
                .inactive(2)
                .build());

        mockMvc.perform(get(BASE_PATH + "/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(10))
                .andExpect(jsonPath("$.data.active").value(8))
                .andExpect(jsonPath("$.data.inactive").value(2));
    }

    @Test
    void createProductWithTooLongNameReturnsBadRequest() throws Exception {
        String body = """
                {
                  "name": "%s",
                  "salePrice": 1500.00,
                  "costPrice": 800.00,
                  "categoryId": "%s",
                  "unitId": "%s"
                }
                """.formatted("x".repeat(256), UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.name").exists());

        verify(productService, never()).createProduct(any());
    }

    @Test
    void createProductWithTooLongBarcodeReturnsBadRequest() throws Exception {
        String body = """
                {
                  "name": "Laptop Dell",
                  "salePrice": 1500.00,
                  "costPrice": 800.00,
                  "categoryId": "%s",
                  "unitId": "%s",
                  "barcode": "%s"
                }
                """.formatted(UUID.randomUUID(), UUID.randomUUID(), "1".repeat(101));

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.barcode").exists());

        verify(productService, never()).createProduct(any());
    }

    @Test
    void createProductWithUnknownFieldReturnsBadRequest() throws Exception {
        String body = """
                {
                  "name": "Laptop Dell",
                  "salePrice": 1500.00,
                  "costPrice": 800.00,
                  "categoryId": "%s",
                  "unitId": "%s",
                  "campoInventado": true
                }
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.campoInventado").exists());

        verify(productService, never()).createProduct(any());
    }
}

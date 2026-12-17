package com.afperdomo.bodegatech.module.category;

import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.common.exception.CategoryInUseException;
import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.common.response.StatusStatsDto;
import com.afperdomo.bodegatech.module.category.controller.CategoryController;
import com.afperdomo.bodegatech.module.category.dto.response.CategoryDetail;
import com.afperdomo.bodegatech.module.category.dto.response.CategoryDto;
import com.afperdomo.bodegatech.module.category.dto.response.CategorySummaryDto;
import com.afperdomo.bodegatech.module.category.service.CategoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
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
 * Tests de contrato HTTP de {@link CategoryController}.
 * Verifica la forma exacta de los 409 de negocio y el 404.
 */
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(controllers = CategoryController.class, properties = "app.api-key=test-api-key")
class CategoryApiContractTest {

    private static final String BASE_PATH = "/api/categories";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CategoryService categoryService;

    @Test
    void createDuplicatedCategoryReturnsConflict() throws Exception {
        when(categoryService.createCategory(any()))
                .thenThrow(new BusinessException("DUPLICATE_CATEGORY_NAME",
                        "Ya existe una categoría con el nombre 'Electrónica'"));

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Electrónica"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/conflict"))
                .andExpect(jsonPath("$.title").value("Conflicto de negocio"))
                .andExpect(jsonPath("$.detail").value("Ya existe una categoría con el nombre 'Electrónica'"))
                .andExpect(jsonPath("$.instance").value(BASE_PATH));
    }

    @Test
    void deleteCategoryInUseReturnsConflictWithBusinessProperties() throws Exception {
        UUID categoryId = UUID.randomUUID();
        doThrow(new CategoryInUseException("Electrónica", 3))
                .when(categoryService).deleteCategory(categoryId);

        mockMvc.perform(delete(BASE_PATH + "/{id}", categoryId))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/category-in-use"))
                .andExpect(jsonPath("$.categoryName").value("Electrónica"))
                .andExpect(jsonPath("$.productCount").value(3));
    }

    @Test
    void getUnknownCategoryReturnsNotFound() throws Exception {
        UUID categoryId = UUID.randomUUID();
        when(categoryService.findCategoryById(categoryId))
                .thenThrow(new ResourceNotFoundException("Categoría", categoryId));

        mockMvc.perform(get(BASE_PATH + "/{id}", categoryId))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://bodegatech.com/errors/not-found"))
                .andExpect(jsonPath("$.detail").value(
                        "Categoría con ID '" + categoryId + "' no fue encontrado"));
    }

    @Test
    void listCategoriesReturnsPagedEnvelope() throws Exception {
        UUID categoryId = UUID.randomUUID();
        CategorySummaryDto summary = CategorySummaryDto.builder()
                .id(categoryId)
                .name("Electrónica")
                .isActive(true)
                .build();

        when(categoryService.findAllCategories(any(), any()))
                .thenReturn(new PageImpl<>(List.of(summary), PageRequest.of(0, 10), 1));

        mockMvc.perform(get(BASE_PATH).param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].name").value("Electrónica"))
                .andExpect(jsonPath("$.data.currentPage").value(1));
    }

    @Test
    void getCategoryReturnsDetail() throws Exception {
        UUID categoryId = UUID.randomUUID();
        CategoryDetail detail = CategoryDetail.builder()
                .id(categoryId)
                .name("Electrónica")
                .isActive(true)
                .build();
        when(categoryService.findCategoryById(categoryId)).thenReturn(detail);

        mockMvc.perform(get(BASE_PATH + "/{id}", categoryId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(categoryId.toString()))
                .andExpect(jsonPath("$.data.name").value("Electrónica"));
    }

    @Test
    void createCategoryReturnsCreated() throws Exception {
        UUID categoryId = UUID.randomUUID();
        CategoryDto created = CategoryDto.builder()
                .id(categoryId)
                .name("Electrónica")
                .isActive(true)
                .build();
        when(categoryService.createCategory(any())).thenReturn(created);

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Electrónica"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Categoría creada exitosamente"))
                .andExpect(jsonPath("$.data.id").value(categoryId.toString()));
    }

    @Test
    void updateCategoryReturnsUpdatedCategory() throws Exception {
        UUID categoryId = UUID.randomUUID();
        CategoryDto updated = CategoryDto.builder()
                .id(categoryId)
                .name("Informática")
                .isActive(true)
                .build();
        when(categoryService.updateCategory(eq(categoryId), any())).thenReturn(updated);

        mockMvc.perform(patch(BASE_PATH + "/{id}", categoryId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Informática"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Categoría actualizada exitosamente"))
                .andExpect(jsonPath("$.data.name").value("Informática"));
    }

    @Test
    void deleteCategoryReturnsNoContent() throws Exception {
        UUID categoryId = UUID.randomUUID();

        mockMvc.perform(delete(BASE_PATH + "/{id}", categoryId))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(categoryService).deleteCategory(categoryId);
    }

    @Test
    void getCategoryStatsReturnsCounts() throws Exception {
        when(categoryService.getStats()).thenReturn(StatusStatsDto.builder()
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
    void createCategoryWithTooLongNameReturnsBadRequest() throws Exception {
        String body = """
                {"name": "%s"}
                """.formatted("x".repeat(101));

        mockMvc.perform(post(BASE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.name").exists());

        verify(categoryService, never()).createCategory(any());
    }
}

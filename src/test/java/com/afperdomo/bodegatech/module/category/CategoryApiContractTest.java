package com.afperdomo.bodegatech.module.category;

import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.common.exception.CategoryInUseException;
import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.module.category.controller.CategoryController;
import com.afperdomo.bodegatech.module.category.service.CategoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de contrato HTTP de {@link CategoryController}.
 * Verifica la forma exacta de los 409 de negocio y el 404.
 */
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
}

package com.afperdomo.bodegatech.module.category;

import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.common.exception.CategoryInUseException;
import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.common.response.StatusStatsDto;
import com.afperdomo.bodegatech.module.category.dto.request.CreateCategoryRequest;
import com.afperdomo.bodegatech.module.category.dto.request.UpdateCategoryRequest;
import com.afperdomo.bodegatech.module.category.dto.response.CategoryDetail;
import com.afperdomo.bodegatech.module.category.dto.response.CategoryDto;
import com.afperdomo.bodegatech.module.category.dto.response.CategorySummaryDto;
import com.afperdomo.bodegatech.module.category.entity.Category;
import com.afperdomo.bodegatech.module.category.mapper.CategoryMapper;
import com.afperdomo.bodegatech.module.category.repository.CategoryRepository;
import com.afperdomo.bodegatech.module.category.service.CategoryService;
import com.afperdomo.bodegatech.module.product.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios de {@link CategoryService}.
 */
@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private CategoryMapper categoryMapper;

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private CategoryService categoryService;

    private UUID categoryId;
    private Category category;
    private CategoryDto categoryDto;
    private CategorySummaryDto summaryDto;
    private CategoryDetail detail;

    @BeforeEach
    void setUp() {
        categoryId = UUID.randomUUID();

        category = Category.builder()
                .name("Electrónica")
                .description("Productos electrónicos")
                .isActive(true)
                .build();
        category.setId(categoryId);

        categoryDto = CategoryDto.builder()
                .id(categoryId)
                .name("Electrónica")
                .description("Productos electrónicos")
                .isActive(true)
                .build();

        summaryDto = CategorySummaryDto.builder().id(categoryId).name("Electrónica").build();
        detail = CategoryDetail.builder().id(categoryId).name("Electrónica").build();
    }

    @Test
    void findAllCategoriesMapsPage() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Category> page = new PageImpl<>(List.of(category), pageable, 1);
        when(categoryRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(categoryMapper.toSummaryDto(category)).thenReturn(summaryDto);

        Page<CategorySummaryDto> result = categoryService.findAllCategories(pageable, true);

        assertThat(result.getContent()).containsExactly(summaryDto);
        verify(categoryRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    void findCategoryByIdReturnsDetail() {
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(categoryMapper.toDetail(category)).thenReturn(detail);

        CategoryDetail result = categoryService.findCategoryById(categoryId);

        assertThat(result).isSameAs(detail);
    }

    @Test
    void findCategoryByIdWithMissingIdThrows() {
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.findCategoryById(categoryId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createCategoryPersistsActiveCategory() {
        CreateCategoryRequest request = CreateCategoryRequest.builder()
                .name("Electrónica")
                .description("Productos electrónicos")
                .build();

        when(categoryRepository.findByNameIgnoreCase("Electrónica")).thenReturn(Optional.empty());
        when(categoryMapper.toEntity(request)).thenReturn(category);
        when(categoryRepository.save(category)).thenReturn(category);
        when(categoryMapper.toDto(category)).thenReturn(categoryDto);

        CategoryDto result = categoryService.createCategory(request);

        assertThat(result).isSameAs(categoryDto);
        assertThat(category.getIsActive()).isTrue();
        verify(categoryRepository).save(category);
    }

    @Test
    void createCategoryWithDuplicatedNameThrows() {
        CreateCategoryRequest request = CreateCategoryRequest.builder().name("Electrónica").build();
        when(categoryRepository.findByNameIgnoreCase("Electrónica")).thenReturn(Optional.of(category));

        assertThatThrownBy(() -> categoryService.createCategory(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Electrónica");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void updateCategoryChangesFieldsWhenNameIsNew() {
        UpdateCategoryRequest request = UpdateCategoryRequest.builder()
                .name("Informática")
                .description("Nueva descripción")
                .isActive(false)
                .build();

        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(categoryRepository.findByNameIgnoreCase("Informática")).thenReturn(Optional.empty());
        when(categoryRepository.save(category)).thenReturn(category);
        when(categoryMapper.toDto(category)).thenReturn(categoryDto);

        categoryService.updateCategory(categoryId, request);

        verify(categoryMapper).updateEntity(request, category);
        verify(categoryRepository).save(category);
    }

    @Test
    void updateCategoryWithMissingIdThrows() {
        UpdateCategoryRequest request = UpdateCategoryRequest.builder().name("Informática").build();
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.updateCategory(categoryId, request))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void updateCategoryWithDuplicatedNameThrows() {
        UpdateCategoryRequest request = UpdateCategoryRequest.builder().name("Informática").build();
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(categoryRepository.findByNameIgnoreCase("Informática")).thenReturn(Optional.of(category));

        assertThatThrownBy(() -> categoryService.updateCategory(categoryId, request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Informática");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void updateCategoryWithSameNameSkipsUniquenessCheck() {
        UpdateCategoryRequest request = UpdateCategoryRequest.builder().name("Electrónica").build();
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(categoryRepository.save(category)).thenReturn(category);
        when(categoryMapper.toDto(category)).thenReturn(categoryDto);

        categoryService.updateCategory(categoryId, request);

        verify(categoryRepository, never()).findByNameIgnoreCase(any());
        verify(categoryRepository).save(category);
    }

    @Test
    void deleteCategoryRemovesCategoryWithoutProducts() {
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(categoryRepository.countByCategoryId(categoryId)).thenReturn(0L);

        categoryService.deleteCategory(categoryId);

        verify(categoryRepository).delete(category);
    }

    @Test
    void deleteCategoryWithProductsThrowsCategoryInUse() {
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(categoryRepository.countByCategoryId(categoryId)).thenReturn(3L);

        assertThatThrownBy(() -> categoryService.deleteCategory(categoryId))
                .isInstanceOf(CategoryInUseException.class)
                .hasMessageContaining("Electrónica")
                .hasMessageContaining("3");

        verify(categoryRepository, never()).delete(any(Category.class));
    }

    @Test
    void deleteCategoryWithMissingIdThrows() {
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.deleteCategory(categoryId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getStatsReturnsCountsByStatus() {
        when(categoryRepository.count()).thenReturn(10L);
        when(categoryRepository.countByIsActive(true)).thenReturn(8L);
        when(categoryRepository.countByIsActive(false)).thenReturn(2L);

        StatusStatsDto stats = categoryService.getStats();

        assertThat(stats.getTotal()).isEqualTo(10L);
        assertThat(stats.getActive()).isEqualTo(8L);
        assertThat(stats.getInactive()).isEqualTo(2L);
    }
}

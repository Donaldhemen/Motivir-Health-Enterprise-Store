package com.motivir.store.catalogue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.motivir.store.catalogue.domain.Category;
import com.motivir.store.catalogue.dto.CategoryRequest;
import com.motivir.store.catalogue.dto.CategoryResponse;
import com.motivir.store.catalogue.repository.CategoryRepository;
import com.motivir.store.catalogue.repository.ProductRepository;
import com.motivir.store.common.error.ApiException;
import com.motivir.store.common.error.ErrorCode;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class CategoryServiceTest {

    private final CategoryRepository categoryRepository = mock(CategoryRepository.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final CategoryService categoryService = new CategoryService(categoryRepository, productRepository);

    @Test
    void listAllReturnsSortedCategoryResponses() {
        Category eye = categoryWithId(3L, "Eye massagers");
        Category fascial = categoryWithId(1L, "Fascial guns");
        when(categoryRepository.findAllByOrderByNameAsc()).thenReturn(List.of(eye, fascial));

        List<CategoryResponse> result = categoryService.listAll();

        assertThat(result).containsExactly(
                new CategoryResponse(3L, "Eye massagers"),
                new CategoryResponse(1L, "Fascial guns"));
    }

    @Test
    void createTrimsNameAndSavesNewCategory() {
        when(categoryRepository.existsByNameIgnoreCase("Neck massagers")).thenReturn(false);
        when(categoryRepository.save(any(Category.class))).thenAnswer(invocation -> {
            Category saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 10L);
            return saved;
        });

        CategoryResponse response = categoryService.create(new CategoryRequest("  Neck massagers  "));

        assertThat(response).isEqualTo(new CategoryResponse(10L, "Neck massagers"));
    }

    @Test
    void createRejectsDuplicateCategoryName() {
        when(categoryRepository.existsByNameIgnoreCase("Fascial guns")).thenReturn(true);

        assertThatThrownBy(() -> categoryService.create(new CategoryRequest(" Fascial guns ")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                });

        verify(categoryRepository, never()).save(any());
    }

    @Test
    void updateRenamesExistingCategory() {
        Category existing = categoryWithId(2L, "Pulse massagers");
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(existing));
        when(categoryRepository.existsByNameIgnoreCaseAndIdNot("Electronic pulse massagers", 2L)).thenReturn(false);
        when(categoryRepository.save(existing)).thenReturn(existing);

        CategoryResponse response = categoryService.update(2L, new CategoryRequest(" Electronic pulse massagers "));

        assertThat(response).isEqualTo(new CategoryResponse(2L, "Electronic pulse massagers"));
    }

    @Test
    void updateThrowsNotFoundWhenCategoryMissing() {
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.update(99L, new CategoryRequest("Updated")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.NOT_FOUND);
                });
    }

    @Test
    void deleteRefusesWhenCategoryStillContainsProducts() {
        Category existing = categoryWithId(1L, "Fascial guns");
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(productRepository.existsByCategoryId(1L)).thenReturn(true);

        assertThatThrownBy(() -> categoryService.delete(1L))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.CATEGORY_NOT_EMPTY);
                });

        verify(categoryRepository, never()).delete(any());
    }

    @Test
    void deleteRemovesEmptyCategory() {
        Category existing = categoryWithId(5L, "Empty category");
        when(categoryRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(productRepository.existsByCategoryId(5L)).thenReturn(false);

        categoryService.delete(5L);

        verify(categoryRepository).delete(existing);
    }

    private static Category categoryWithId(Long id, String name) {
        Category category = new Category(name);
        ReflectionTestUtils.setField(category, "id", id);
        return category;
    }
}

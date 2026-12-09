package com.motivir.store.catalogue.service;

import com.motivir.store.catalogue.domain.Category;
import com.motivir.store.catalogue.dto.CategoryRequest;
import com.motivir.store.catalogue.dto.CategoryResponse;
import com.motivir.store.catalogue.repository.CategoryRepository;
import com.motivir.store.catalogue.repository.ProductRepository;
import com.motivir.store.common.error.ApiException;
import com.motivir.store.common.error.ErrorCode;
import com.motivir.store.common.error.ErrorDetail;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    public List<CategoryResponse> listAll() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(CategoryResponse::from)
                .toList();
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String normalizedName = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Category already exists",
                    List.of(new ErrorDetail("name", "Category name already exists")));
        }
        Category saved = categoryRepository.save(new Category(normalizedName));
        return CategoryResponse.from(saved);
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Category not found"));

        String normalizedName = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(normalizedName, id)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Category already exists",
                    List.of(new ErrorDetail("name", "Category name already exists")));
        }

        category.setName(normalizedName);
        return CategoryResponse.from(categoryRepository.save(category));
    }

    @Transactional
    public void delete(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Category not found"));

        // Business rule: a category that still has products cannot be deleted.
        if (productRepository.existsByCategoryId(id)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    ErrorCode.CATEGORY_NOT_EMPTY,
                    "Cannot delete category because it still contains products");
        }

        categoryRepository.delete(category);
    }
}


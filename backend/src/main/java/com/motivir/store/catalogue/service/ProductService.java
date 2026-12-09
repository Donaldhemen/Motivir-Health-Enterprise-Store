package com.motivir.store.catalogue.service;

import com.motivir.store.catalogue.domain.Category;
import com.motivir.store.catalogue.domain.Product;
import com.motivir.store.catalogue.dto.AdminProductRequest;
import com.motivir.store.catalogue.dto.AdminProductResponse;
import com.motivir.store.catalogue.dto.ProductResponse;
import com.motivir.store.catalogue.dto.UpdateProductPriceRequest;
import com.motivir.store.catalogue.dto.UpdateProductStockRequest;
import com.motivir.store.catalogue.repository.CategoryRepository;
import com.motivir.store.catalogue.repository.ProductRepository;
import com.motivir.store.catalogue.repository.ProductSpecifications;
import com.motivir.store.common.dto.PageResponse;
import com.motivir.store.common.error.ApiException;
import com.motivir.store.common.error.ErrorCode;
import com.motivir.store.common.error.ErrorDetail;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductService {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 50;

    private static final Map<String, Sort> SORT_OPTIONS = Map.of(
            "newest", Sort.by(Sort.Direction.DESC, "id"),
            "price_asc", Sort.by(Sort.Direction.ASC, "price").and(Sort.by(Sort.Direction.ASC, "id")),
            "price,asc", Sort.by(Sort.Direction.ASC, "price").and(Sort.by(Sort.Direction.ASC, "id")),
            "price_desc", Sort.by(Sort.Direction.DESC, "price").and(Sort.by(Sort.Direction.ASC, "id")),
            "price,desc", Sort.by(Sort.Direction.DESC, "price").and(Sort.by(Sort.Direction.ASC, "id")),
            "name_asc", Sort.by(Sort.Direction.ASC, "name").and(Sort.by(Sort.Direction.ASC, "id")),
            "name,asc", Sort.by(Sort.Direction.ASC, "name").and(Sort.by(Sort.Direction.ASC, "id")),
            "name_desc", Sort.by(Sort.Direction.DESC, "name").and(Sort.by(Sort.Direction.ASC, "id")),
            "name,desc", Sort.by(Sort.Direction.DESC, "name").and(Sort.by(Sort.Direction.ASC, "id")));

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public ProductService(ProductRepository productRepository, CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    public PageResponse<ProductResponse> listPublicProducts(
            String category, String query, String sort, int page, int size) {
        Pageable pageable = buildPageable(page, size, sort);
        var spec = ProductSpecifications.withFilter(Boolean.TRUE, category, query, false);
        var result = productRepository.findAll(spec, pageable).map(ProductResponse::from);
        return PageResponse.from(result);
    }

    public ProductResponse getPublicProduct(Long id) {
        Product product = productRepository.findWithCategoryByIdAndActiveTrue(id)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Product not found"));
        return ProductResponse.from(product);
    }

    public PageResponse<AdminProductResponse> listAdminProducts(
            String category, String query, Boolean active, String sort, int page, int size) {
        Pageable pageable = buildPageable(page, size, sort);
        var spec = ProductSpecifications.withFilter(active, category, query, true);
        var result = productRepository.findAll(spec, pageable).map(AdminProductResponse::from);
        return PageResponse.from(result);
    }

    @Transactional
    public AdminProductResponse createProduct(AdminProductRequest request) {
        Category category = findCategoryOrThrow(request.categoryId());
        String normalizedSku = request.sku().trim();
        if (productRepository.existsBySkuIgnoreCase(normalizedSku)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "SKU already exists",
                    List.of(new ErrorDetail("sku", "SKU already exists")));
        }

        boolean active = request.active() == null || request.active();
        Product product = new Product(
                request.name().trim(),
                trimOrNull(request.description()),
                normalizePrice(request.price()),
                request.stock(),
                trimOrNull(request.imageUrl()),
                category,
                normalizedSku,
                active);

        return AdminProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public AdminProductResponse updateProduct(Long id, AdminProductRequest request) {
        Product product = findProductWithCategoryOrThrow(id);
        Category category = findCategoryOrThrow(request.categoryId());
        String normalizedSku = request.sku().trim();

        if (productRepository.existsBySkuIgnoreCaseAndIdNot(normalizedSku, id)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "SKU already exists",
                    List.of(new ErrorDetail("sku", "SKU already exists")));
        }

        product.setName(request.name().trim());
        product.setDescription(trimOrNull(request.description()));
        product.setPrice(normalizePrice(request.price()));
        product.setStock(request.stock());
        product.setImageUrl(trimOrNull(request.imageUrl()));
        product.setCategory(category);
        product.setSku(normalizedSku);
        if (request.active() != null) {
            product.setActive(request.active());
        }

        return AdminProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public AdminProductResponse updatePrice(Long id, UpdateProductPriceRequest request) {
        Product product = findProductWithCategoryOrThrow(id);
        product.setPrice(normalizePrice(request.price()));
        return AdminProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public AdminProductResponse updateStock(Long id, UpdateProductStockRequest request) {
        Product product = findProductWithCategoryOrThrow(id);
        product.setStock(request.stock());
        return AdminProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public void deleteOrHideProduct(Long id) {
        Product product = findProductWithCategoryOrThrow(id);
        // Products that appear in any order are hidden (active=false), never deleted.
        if (productRepository.appearsInAnyOrder(id)) {
            product.setActive(false);
            productRepository.save(product);
            return;
        }
        productRepository.delete(product);
    }

    Pageable buildPageable(int page, int size, String sort) {
        if (page < 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Page index must be 0 or greater",
                    List.of(new ErrorDetail("page", "Page index must not be negative")));
        }
        if (size < 1) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Page size must be at least 1",
                    List.of(new ErrorDetail("size", "Page size must be at least 1")));
        }
        int clampedSize = Math.min(size, MAX_PAGE_SIZE);
        Sort resolvedSort = resolveSort(sort);
        return PageRequest.of(page, clampedSize, resolvedSort);
    }

    private Sort resolveSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return SORT_OPTIONS.get("newest");
        }
        Sort resolved = SORT_OPTIONS.get(sort.trim().toLowerCase(Locale.ROOT));
        if (resolved == null) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Unsupported sort option",
                    List.of(new ErrorDetail("sort", "Allowed values: newest, price_asc, price_desc, name_asc, name_desc")));
        }
        return resolved;
    }

    private Category findCategoryOrThrow(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Category not found"));
    }

    private Product findProductWithCategoryOrThrow(Long id) {
        return productRepository.findWithCategoryById(id)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Product not found"));
    }

    private static BigDecimal normalizePrice(BigDecimal price) {
        return price.setScale(2, RoundingMode.HALF_UP);
    }

    private static String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}


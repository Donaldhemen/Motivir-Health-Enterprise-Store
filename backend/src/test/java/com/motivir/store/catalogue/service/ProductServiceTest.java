package com.motivir.store.catalogue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.motivir.store.catalogue.domain.Category;
import com.motivir.store.catalogue.domain.Product;
import com.motivir.store.catalogue.domain.StockStatus;
import com.motivir.store.catalogue.dto.AdminProductRequest;
import com.motivir.store.catalogue.dto.AdminProductResponse;
import com.motivir.store.catalogue.dto.ProductResponse;
import com.motivir.store.catalogue.dto.UpdateProductPriceRequest;
import com.motivir.store.catalogue.dto.UpdateProductStockRequest;
import com.motivir.store.catalogue.repository.CategoryRepository;
import com.motivir.store.catalogue.repository.ProductRepository;
import com.motivir.store.common.dto.PageResponse;
import com.motivir.store.common.error.ApiException;
import com.motivir.store.common.error.ErrorCode;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class ProductServiceTest {

    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final CategoryRepository categoryRepository = mock(CategoryRepository.class);
    private final ProductService productService = new ProductService(productRepository, categoryRepository);

    @Test
    @SuppressWarnings("unchecked")
    void listPublicProductsClampsPageSizeTo50AndMapsResponse() {
        Category category = categoryWithId(1L, "Fascial guns");
        Product product = productWithId(11L, "ProDeep Gun", new BigDecimal("65000.00"), 4, category, "MHE-FG-001", true);

        when(productRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(List.of(product), invocation.getArgument(1), 1));

        PageResponse<ProductResponse> page = productService.listPublicProducts("1", "gun", "price_asc", 0, 100);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(productRepository).findAll(any(Specification.class), pageableCaptor.capture());

        Pageable usedPageable = pageableCaptor.getValue();
        assertThat(usedPageable.getPageNumber()).isZero();
        assertThat(usedPageable.getPageSize()).isEqualTo(ProductService.MAX_PAGE_SIZE);
        assertThat(usedPageable.getSort().getOrderFor("price")).isNotNull();
        assertThat(usedPageable.getSort().getOrderFor("price").getDirection()).isEqualTo(Sort.Direction.ASC);

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).stockStatus()).isEqualTo(StockStatus.LOW_STOCK);
        assertThat(page.content().get(0).price()).isEqualByComparingTo("65000.00");
    }

    @Test
    void buildPageableRejectsNegativePageZeroSizeAndUnsupportedSort() {
        assertThatThrownBy(() -> productService.buildPageable(-1, 20, "newest"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));

        assertThatThrownBy(() -> productService.buildPageable(0, 0, "newest"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));

        assertThatThrownBy(() -> productService.buildPageable(0, 20, "rating_desc"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void getPublicProductThrowsNotFoundWhenMissingOrInactive() {
        when(productRepository.findWithCategoryByIdAndActiveTrue(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.getPublicProduct(99L))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.NOT_FOUND);
                });
    }

    @Test
    void createProductNormalizesPriceAndDefaultsActiveToTrue() {
        Category category = categoryWithId(2L, "Pulse massagers");
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));
        when(productRepository.existsBySkuIgnoreCase("MHE-PM-002")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 21L);
            return saved;
        });

        AdminProductRequest request = new AdminProductRequest(
                "  Pulse Unit  ",
                "   ",
                new BigDecimal("28000.5"),
                12,
                " https://example.com/img.jpg ",
                2L,
                " MHE-PM-002 ",
                null);

        AdminProductResponse response = productService.createProduct(request);

        assertThat(response.id()).isEqualTo(21L);
        assertThat(response.name()).isEqualTo("Pulse Unit");
        assertThat(response.description()).isNull();
        assertThat(response.price()).isEqualByComparingTo("28000.50");
        assertThat(response.stock()).isEqualTo(12);
        assertThat(response.stockStatus()).isEqualTo(StockStatus.IN_STOCK);
        assertThat(response.sku()).isEqualTo("MHE-PM-002");
        assertThat(response.active()).isTrue();
    }

    @Test
    void createProductRejectsDuplicateSku() {
        Category category = categoryWithId(2L, "Pulse massagers");
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));
        when(productRepository.existsBySkuIgnoreCase("MHE-PM-001")).thenReturn(true);

        AdminProductRequest request = new AdminProductRequest(
                "Pulse Unit",
                "Description",
                new BigDecimal("28000.00"),
                10,
                null,
                2L,
                "MHE-PM-001",
                true);

        assertThatThrownBy(() -> productService.createProduct(request))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                });

        verify(productRepository, never()).save(any());
    }

    @Test
    void updateProductUpdatesFieldsWhenSkuUniqueForOtherProducts() {
        Category oldCategory = categoryWithId(1L, "Fascial guns");
        Category newCategory = categoryWithId(3L, "Eye massagers");
        Product existing = productWithId(5L, "Old Name", new BigDecimal("10000.00"), 3, oldCategory, "SKU-OLD", true);

        when(productRepository.findWithCategoryById(5L)).thenReturn(Optional.of(existing));
        when(categoryRepository.findById(3L)).thenReturn(Optional.of(newCategory));
        when(productRepository.existsBySkuIgnoreCaseAndIdNot("SKU-NEW", 5L)).thenReturn(false);
        when(productRepository.save(existing)).thenReturn(existing);

        AdminProductRequest request = new AdminProductRequest(
                "CalmView Eye Massager",
                "Heated air compression",
                new BigDecimal("42000.00"),
                7,
                "/images/eye.jpg",
                3L,
                "SKU-NEW",
                false);

        AdminProductResponse response = productService.updateProduct(5L, request);

        assertThat(response.name()).isEqualTo("CalmView Eye Massager");
        assertThat(response.categoryId()).isEqualTo(3L);
        assertThat(response.price()).isEqualByComparingTo("42000.00");
        assertThat(response.stock()).isEqualTo(7);
        assertThat(response.sku()).isEqualTo("SKU-NEW");
        assertThat(response.active()).isFalse();
    }

    @Test
    void updatePriceAndStockPersistNormalizedValues() {
        Category category = categoryWithId(1L, "Fascial guns");
        Product existing = productWithId(5L, "ProDeep", new BigDecimal("65000.00"), 10, category, "MHE-FG-001", true);

        when(productRepository.findWithCategoryById(5L)).thenReturn(Optional.of(existing));
        when(productRepository.save(existing)).thenReturn(existing);

        AdminProductResponse priceUpdated = productService.updatePrice(5L, new UpdateProductPriceRequest(new BigDecimal("69999.9")));
        assertThat(priceUpdated.price()).isEqualByComparingTo("69999.90");

        AdminProductResponse stockUpdated = productService.updateStock(5L, new UpdateProductStockRequest(0));
        assertThat(stockUpdated.stock()).isZero();
        assertThat(stockUpdated.stockStatus()).isEqualTo(StockStatus.OUT_OF_STOCK);
    }

    @Test
    void deleteOrHideProductDeactivatesInsteadOfDeletingWhenReferencedInOrder() {
        Category category = categoryWithId(1L, "Fascial guns");
        Product existing = productWithId(7L, "Ordered Gun", new BigDecimal("65000.00"), 5, category, "MHE-FG-007", true);

        when(productRepository.findWithCategoryById(7L)).thenReturn(Optional.of(existing));
        when(productRepository.appearsInAnyOrder(7L)).thenReturn(true);

        productService.deleteOrHideProduct(7L);

        assertThat(existing.isActive()).isFalse();
        verify(productRepository).save(existing);
        verify(productRepository, never()).delete(any(Product.class));
    }

    @Test
    void deleteOrHideProductDeletesPhysicallyWhenNeverOrdered() {
        Category category = categoryWithId(1L, "Fascial guns");
        Product existing = productWithId(8L, "Unused Gun", new BigDecimal("65000.00"), 5, category, "MHE-FG-008", true);

        when(productRepository.findWithCategoryById(8L)).thenReturn(Optional.of(existing));
        when(productRepository.appearsInAnyOrder(8L)).thenReturn(false);

        productService.deleteOrHideProduct(8L);

        verify(productRepository).delete(existing);
        verify(productRepository, never()).save(any());
    }

    private static Category categoryWithId(Long id, String name) {
        Category category = new Category(name);
        ReflectionTestUtils.setField(category, "id", id);
        return category;
    }

    private static Product productWithId(
            Long id,
            String name,
            BigDecimal price,
            int stock,
            Category category,
            String sku,
            boolean active) {
        Product product = new Product(name, "Desc", price, stock, "/images/p.jpg", category, sku, active);
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }
}

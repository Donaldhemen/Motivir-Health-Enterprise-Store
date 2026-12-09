package com.motivir.store.catalogue.controller;

import com.motivir.store.catalogue.dto.AdminProductRequest;
import com.motivir.store.catalogue.dto.AdminProductResponse;
import com.motivir.store.catalogue.dto.UpdateProductPriceRequest;
import com.motivir.store.catalogue.dto.UpdateProductStockRequest;
import com.motivir.store.catalogue.service.ProductService;
import com.motivir.store.common.dto.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/products")
public class AdminProductController {

    private final ProductService productService;

    public AdminProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public PageResponse<AdminProductResponse> listProducts(
            @RequestParam(required = false) String category,
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return productService.listAdminProducts(category, query, active, sort, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminProductResponse createProduct(@Valid @RequestBody AdminProductRequest request) {
        return productService.createProduct(request);
    }

    @PutMapping("/{id}")
    public AdminProductResponse updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody AdminProductRequest request) {
        return productService.updateProduct(id, request);
    }

    @PatchMapping("/{id}/price")
    public AdminProductResponse updatePrice(
            @PathVariable Long id,
            @Valid @RequestBody UpdateProductPriceRequest request) {
        return productService.updatePrice(id, request);
    }

    @PatchMapping("/{id}/stock")
    public AdminProductResponse updateStock(
            @PathVariable Long id,
            @Valid @RequestBody UpdateProductStockRequest request) {
        return productService.updateStock(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(@PathVariable Long id) {
        productService.deleteOrHideProduct(id);
    }
}

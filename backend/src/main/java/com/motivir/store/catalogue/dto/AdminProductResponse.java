package com.motivir.store.catalogue.dto;

import com.motivir.store.catalogue.domain.Product;
import com.motivir.store.catalogue.domain.StockStatus;
import java.math.BigDecimal;

public record AdminProductResponse(
        Long id,
        String name,
        String description,
        BigDecimal price,
        int stock,
        StockStatus stockStatus,
        String imageUrl,
        Long categoryId,
        String categoryName,
        String sku,
        boolean active,
        Long version
) {
    public static AdminProductResponse from(Product product) {
        return new AdminProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getStock(),
                StockStatus.fromStock(product.getStock()),
                product.getImageUrl(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                product.getSku(),
                product.isActive(),
                product.getVersion());
    }
}


package com.motivir.store.catalogue.dto;

import com.motivir.store.catalogue.domain.Product;
import com.motivir.store.catalogue.domain.StockStatus;
import java.math.BigDecimal;

public record ProductResponse(
        Long id,
        String name,
        String description,
        BigDecimal price,
        StockStatus stockStatus,
        String imageUrl,
        Long categoryId,
        String categoryName,
        String sku
) {
    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                StockStatus.fromStock(product.getStock()),
                product.getImageUrl(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                product.getSku());
    }
}


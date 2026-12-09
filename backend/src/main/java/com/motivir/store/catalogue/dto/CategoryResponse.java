package com.motivir.store.catalogue.dto;

import com.motivir.store.catalogue.domain.Category;

public record CategoryResponse(Long id, String name) {
    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getName());
    }
}


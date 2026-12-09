package com.motivir.store.catalogue.repository;

import com.motivir.store.catalogue.domain.Category;
import com.motivir.store.catalogue.domain.Product;
import jakarta.persistence.criteria.Fetch;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class ProductSpecifications {

    private ProductSpecifications() {}

    @SuppressWarnings("unchecked")
    public static Specification<Product> withFilter(
            Boolean activeOnly,
            String categoryFilter,
            String searchQuery,
            boolean includeSkuInSearch) {
        return (root, query, cb) -> {
            Fetch<Product, Category> categoryFetch = null;
            if (query != null && query.getResultType() != Long.class && query.getResultType() != long.class) {
                categoryFetch = root.fetch("category", JoinType.INNER);
            }
            var predicates = cb.conjunction();

            if (activeOnly != null) {
                predicates = cb.and(predicates, cb.equal(root.get("active"), activeOnly));
            }

            if (categoryFilter != null && !categoryFilter.isBlank()) {
                String trimmed = categoryFilter.trim();
                // Reuse the fetch join when the JPA provider exposes it as a Join to avoid duplicate INNER JOINs.
                Join<Product, Category> categoryJoin = categoryFetch instanceof Join<?, ?> existingJoin
                        ? (Join<Product, Category>) existingJoin
                        : root.join("category", JoinType.INNER);
                Long numericId = tryParseLong(trimmed);
                if (numericId != null) {
                    predicates = cb.and(predicates, cb.equal(categoryJoin.get("id"), numericId));
                } else {
                    predicates = cb.and(
                            predicates,
                            cb.equal(cb.lower(categoryJoin.get("name")), trimmed.toLowerCase(Locale.ROOT)));
                }
            }

            if (searchQuery != null && !searchQuery.isBlank()) {
                String pattern = "%" + searchQuery.trim().toLowerCase(Locale.ROOT) + "%";
                var nameMatch = cb.like(cb.lower(root.get("name")), pattern);
                var descMatch = cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern);
                if (includeSkuInSearch) {
                    var skuMatch = cb.like(cb.lower(root.get("sku")), pattern);
                    predicates = cb.and(predicates, cb.or(nameMatch, descMatch, skuMatch));
                } else {
                    predicates = cb.and(predicates, cb.or(nameMatch, descMatch));
                }
            }

            return predicates;
        };
    }

    private static Long tryParseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}


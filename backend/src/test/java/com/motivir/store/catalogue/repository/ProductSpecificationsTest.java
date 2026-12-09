package com.motivir.store.catalogue.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import com.motivir.store.catalogue.domain.Category;
import com.motivir.store.catalogue.domain.Product;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Fetch;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;

class ProductSpecificationsTest {

    @Test
    @SuppressWarnings("unchecked")
    void selectQueryReusesCategoryFetchWithoutCreatingDuplicateJoin() {
        Root<Product> root = mock(Root.class);
        CriteriaQuery<Product> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);
        Fetch<Product, Category> fetchAndJoin = mock(Fetch.class, withSettings().extraInterfaces(Join.class));
        Join<Product, Category> joinView = (Join<Product, Category>) fetchAndJoin;

        Path<Object> categoryIdPath = mock(Path.class);

        when(query.getResultType()).thenReturn(Product.class);
        when(root.fetch("category", JoinType.INNER)).thenReturn((Fetch) fetchAndJoin);
        when(joinView.get("id")).thenReturn(categoryIdPath);

        Predicate result = ProductSpecifications.withFilter(true, "2", null, false)
                .toPredicate(root, query, cb);

        assertThat(result).isNotNull();
        verify(root, times(1)).fetch("category", JoinType.INNER);
        verify(root, never()).join(anyString(), any(JoinType.class));
        verify(cb).equal(categoryIdPath, 2L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void countQuerySkipsFetchAndJoinsCategoryOnceByName() {
        Root<Product> root = mock(Root.class);
        CriteriaQuery<Long> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);
        Join<Product, Category> categoryJoin = mock(Join.class);

        Path<String> categoryNamePath = mock(Path.class);

        when(query.getResultType()).thenReturn(Long.class);
        when(root.<Product, Category>join("category", JoinType.INNER)).thenReturn(categoryJoin);
        when(categoryJoin.<String>get("name")).thenReturn(categoryNamePath);

        Predicate result = ProductSpecifications.withFilter(null, " Fascial Guns ", null, false)
                .toPredicate(root, query, cb);

        assertThat(result).isNotNull();
        verify(root, never()).fetch(anyString(), any(JoinType.class));
        verify(root, times(1)).join("category", JoinType.INNER);
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchIncludesSkuOnlyWhenRequested() {
        Root<Product> root = mock(Root.class);
        CriteriaQuery<Product> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);

        when(query.getResultType()).thenReturn(Product.class);

        ProductSpecifications.withFilter(null, null, "MHE-FG", false).toPredicate(root, query, cb);
        verify(root, never()).get("sku");

        ProductSpecifications.withFilter(null, null, "MHE-FG", true).toPredicate(root, query, cb);
        verify(root, times(1)).get("sku");
    }
}

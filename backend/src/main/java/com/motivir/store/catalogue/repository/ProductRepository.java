package com.motivir.store.catalogue.repository;

import com.motivir.store.catalogue.domain.Product;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    @EntityGraph(attributePaths = "category")
    Optional<Product> findWithCategoryById(Long id);

    @EntityGraph(attributePaths = "category")
    Optional<Product> findWithCategoryByIdAndActiveTrue(Long id);

    boolean existsByCategoryId(Long categoryId);

    boolean existsBySkuIgnoreCase(String sku);

    boolean existsBySkuIgnoreCaseAndIdNot(String sku, Long id);

    @Query(value = "SELECT EXISTS(SELECT 1 FROM order_items WHERE product_id = :productId)", nativeQuery = true)
    boolean appearsInAnyOrder(@Param("productId") Long productId);
}


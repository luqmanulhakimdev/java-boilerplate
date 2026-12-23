package com.boilerplate.app.module.product.repository;

import com.boilerplate.app.module.product.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    Optional<Product> findByIdAndDeletedAtIsNull(UUID id);

    boolean existsBySkuIgnoreCaseAndDeletedAtIsNull(String sku);

    long countByDeletedAtIsNull();

    @Query("""
            SELECT p FROM Product p
            WHERE p.deletedAt IS NULL
              AND (:category IS NULL OR LOWER(p.category) = LOWER(:category))
              AND (:keyword IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(p.sku) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<Product> searchActive(@Param("category") String category,
                               @Param("keyword") String keyword,
                               Pageable pageable);
}

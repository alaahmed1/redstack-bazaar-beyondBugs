package com.redstack.bazaar.repository;

import com.redstack.bazaar.dto.LowStockProductResponse;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.enums.Category;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    Optional<Product> findByNameAndVendor_Id(String name, UUID vendorId);

    List<Product> findByVendor_IdOrderByNameAsc(UUID vendorId);

    // Search and filter products
    @Query("""
            SELECT p FROM Product p
            WHERE (:category IS NULL OR p.category = :category)
            AND (:q IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :q, '%')))
            AND (:minPrice IS NULL OR p.price >= :minPrice)
            AND (:maxPrice IS NULL OR p.price <= :maxPrice)
            """)
    Page<Product> searchProducts(
            @Param("category") Category category,
            @Param("q") String q,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable
    );

    /** Products with stock strictly below the threshold, emptiest first. */
    @Query("""
            SELECT new com.redstack.bazaar.dto.LowStockProductResponse(p.id, p.name, p.stock)
            FROM Product p
            WHERE p.stock < :threshold
            ORDER BY p.stock ASC, p.name ASC, p.id ASC
            """)
    List<LowStockProductResponse> findLowStock(@Param("threshold") int threshold);
}
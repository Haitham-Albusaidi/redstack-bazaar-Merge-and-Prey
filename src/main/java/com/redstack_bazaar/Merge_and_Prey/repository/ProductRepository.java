package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.DTO.LowStockProductResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    List<Product> findAllByVendor_User_IdOrderByNameAscIdAsc(UUID userId);

    @Query(
            value = """
                SELECT p
                FROM Product p
                WHERE (:category IS NULL OR p.category = :category)
                  AND (
                        :query IS NULL
                        OR LOWER(p.name) LIKE :pattern
                        OR LOWER(p.description) LIKE :pattern
                  )
                  AND (:minPrice IS NULL OR p.price >= :minPrice)
                  AND (:maxPrice IS NULL OR p.price <= :maxPrice)
                """,
            countQuery = """
                SELECT COUNT(p)
                FROM Product p
                WHERE (:category IS NULL OR p.category = :category)
                  AND (
                        :query IS NULL
                        OR LOWER(p.name) LIKE :pattern
                        OR LOWER(p.description) LIKE :pattern
                  )
                  AND (:minPrice IS NULL OR p.price >= :minPrice)
                  AND (:maxPrice IS NULL OR p.price <= :maxPrice)
                """
    )
    Page<Product> searchPublicProducts(
            @Param("category") Category category,
            @Param("query") String query,
            @Param("pattern") String pattern,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable
    );
    // Finds products whose stock is strictly below the given threshold
    @Query("""
        SELECT new com.redstack_bazaar.Merge_and_Prey.DTO.LowStockProductResponse(p.id, p.name, p.stock)
        FROM Product p
        WHERE p.stock < :threshold
        ORDER BY p.stock ASC, p.name ASC
        """)
    List<LowStockProductResponse> findLowStockProducts(@Param("threshold") int threshold);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT product FROM Product product WHERE product.id = :productId")
    Optional<Product> findByIdForUpdate(@Param("productId") UUID productId);
}

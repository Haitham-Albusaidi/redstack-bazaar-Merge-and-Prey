package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.DTO.CategoryRevenueResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.TopProductResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.VendorRevenueResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.OrderItem;
import com.redstack_bazaar.Merge_and_Prey.enums.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {

    // Aggregates top-selling products by summed quantity for the given order statuses
    @Query("""
            SELECT new com.redstack_bazaar.Merge_and_Prey.DTO.TopProductResponse(
                product.id, product.name, SUM(item.quantity)
            )
            FROM OrderItem item
            JOIN item.product product
            JOIN item.order customerOrder
            WHERE customerOrder.status IN :statuses
            GROUP BY product.id, product.name
            ORDER BY SUM(item.quantity) DESC, product.id ASC
            """)
    List<TopProductResponse> findTopProducts(
            @Param("statuses") Collection<OrderStatus> statuses,
            Pageable pageable
    );

    // Aggregates merchandise revenue per vendor for the given order statuses
    @Query("""
            SELECT new com.redstack_bazaar.Merge_and_Prey.DTO.VendorRevenueResponse(
                vendor.id, vendor.shopName, SUM(item.unitPrice * item.quantity)
            )
            FROM OrderItem item
            JOIN item.product product
            JOIN product.vendor vendor
            JOIN item.order customerOrder
            WHERE customerOrder.status IN :statuses
            GROUP BY vendor.id, vendor.shopName
            ORDER BY SUM(item.unitPrice * item.quantity) DESC, vendor.id ASC
            """)
    List<VendorRevenueResponse> findRevenueByVendor(
            @Param("statuses") Collection<OrderStatus> statuses
    );

    // Aggregates merchandise revenue per category for the given order statuses
    @Query("""
            SELECT new com.redstack_bazaar.Merge_and_Prey.DTO.CategoryRevenueResponse(
                product.category, SUM(item.unitPrice * item.quantity)
            )
            FROM OrderItem item
            JOIN item.product product
            JOIN item.order customerOrder
            WHERE customerOrder.status IN :statuses
            GROUP BY product.category
            ORDER BY SUM(item.unitPrice * item.quantity) DESC, product.category ASC
            """)
    List<CategoryRevenueResponse> findRevenueByCategory(
            @Param("statuses") Collection<OrderStatus> statuses
    );
}

package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.DTO.OrderLookupResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.CustomerOrder;
import com.redstack_bazaar.Merge_and_Prey.enums.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, UUID> {

	@Query("""
			SELECT new com.redstack_bazaar.Merge_and_Prey.DTO.OrderLookupResponse(
				customerOrder.id, customerOrder.status, customerOrder.placedAt, customer.fullName
			)
			FROM CustomerOrder customerOrder
			JOIN customerOrder.customer customer
			WHERE customerOrder.status IN :statuses
			ORDER BY customerOrder.placedAt DESC, customerOrder.id ASC
			""")
	List<OrderLookupResponse> findUpdatableOrders(@Param("statuses") Set<OrderStatus> statuses);

	@EntityGraph(attributePaths = {"customer", "items.product.vendor.user"})
	@Query("SELECT DISTINCT customerOrder FROM CustomerOrder customerOrder")
	List<CustomerOrder> findAllWithItemsAndProducts();

	@EntityGraph(attributePaths = {"customer", "items.product.vendor.user"})
	@Query("SELECT DISTINCT customerOrder FROM CustomerOrder customerOrder "
			+ "WHERE customerOrder.customer.id = :customerId")
	List<CustomerOrder> findAllByCustomerIdWithItems(@Param("customerId") UUID customerId);

	@EntityGraph(attributePaths = {"customer", "items.product.vendor.user"})
	@Query("SELECT DISTINCT customerOrder FROM CustomerOrder customerOrder "
			+ "JOIN customerOrder.items orderItem "
			+ "WHERE orderItem.product.vendor.user.id = :vendorId")
	List<CustomerOrder> findAllForVendor(@Param("vendorId") UUID vendorId);

	@EntityGraph(attributePaths = {"customer", "items.product.vendor.user"})
	@Query("SELECT customerOrder FROM CustomerOrder customerOrder "
			+ "WHERE customerOrder.id = :orderId")
	Optional<CustomerOrder> findByIdWithItems(@Param("orderId") UUID orderId);

	// Locks the order row for update to prevent concurrent status transitions.
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT customerOrder FROM CustomerOrder customerOrder "
			+ "WHERE customerOrder.id = :orderId")
	Optional<CustomerOrder> findByIdForUpdate(@Param("orderId") UUID orderId);
}

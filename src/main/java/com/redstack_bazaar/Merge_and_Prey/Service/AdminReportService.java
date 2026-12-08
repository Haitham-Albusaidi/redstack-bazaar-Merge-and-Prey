package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.CategoryRevenueResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.LowStockProductResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.TopProductResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.VendorRevenueResponse;
import com.redstack_bazaar.Merge_and_Prey.enums.OrderStatus;
import com.redstack_bazaar.Merge_and_Prey.repository.OrderItemRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.ProductRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Provides admin sales and stock reports using aggregated JPQL queries.
 * Sales and revenue reports count PAID, SHIPPED, and DELIVERED orders and exclude PLACED and CANCELLED.
 */
@Service
public class AdminReportService {

	public static final Set<OrderStatus> COUNTED_SALES_STATUSES =
			EnumSet.of(OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.DELIVERED);
	public static final int TOP_PRODUCTS_LIMIT = 5;
	public static final int LOW_STOCK_THRESHOLD = 5;

	private final OrderItemRepository orderItemRepository;
	private final ProductRepository productRepository;

	// Injects the order item and product repositories
	public AdminReportService(OrderItemRepository orderItemRepository, ProductRepository productRepository) {
		this.orderItemRepository = orderItemRepository;
		this.productRepository = productRepository;
	}

	// Returns the top five products by summed units sold for counted order statuses
	@Transactional(readOnly = true)
	public List<TopProductResponse> getTopProducts() {
		return orderItemRepository.findTopProducts(COUNTED_SALES_STATUSES, PageRequest.of(0, TOP_PRODUCTS_LIMIT));
	}

	// Returns merchandise revenue grouped by vendor for counted order statuses
	@Transactional(readOnly = true)
	public List<VendorRevenueResponse> getRevenueByVendor() {
		return orderItemRepository.findRevenueByVendor(COUNTED_SALES_STATUSES);
	}

	// Returns merchandise revenue grouped by category for counted order statuses
	@Transactional(readOnly = true)
	public List<CategoryRevenueResponse> getRevenueByCategory() {
		return orderItemRepository.findRevenueByCategory(COUNTED_SALES_STATUSES);
	}

	// Returns products with stock strictly below five
	@Transactional(readOnly = true)
	public List<LowStockProductResponse> getLowStockProducts() {
		return productRepository.findLowStockProducts(LOW_STOCK_THRESHOLD);
	}
}

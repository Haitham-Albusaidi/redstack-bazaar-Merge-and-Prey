package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.CategoryRevenueResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.LowStockProductResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.TopProductResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.VendorRevenueResponse;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import com.redstack_bazaar.Merge_and_Prey.enums.OrderStatus;
import com.redstack_bazaar.Merge_and_Prey.repository.OrderItemRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

class AdminReportServiceTest {

	private OrderItemRepository orderItemRepository;
	private ProductRepository productRepository;
	private AdminReportService adminReportService;

	// Initializes mocked repositories and the service under test
	@BeforeEach
	void setUp() {
		orderItemRepository = mock(OrderItemRepository.class);
		productRepository = mock(ProductRepository.class);
		adminReportService = new AdminReportService();
		setField(adminReportService, "orderItemRepository", orderItemRepository);
		setField(adminReportService, "productRepository", productRepository);
	}

	// Verifies counted sales statuses include PAID, SHIPPED, DELIVERED and exclude PLACED, CANCELLED
	@Test
	void countedStatusesIncludePaidShippedDeliveredOnly() {
		Set<OrderStatus> statuses = AdminReportService.COUNTED_SALES_STATUSES;
		assertTrue(statuses.contains(OrderStatus.PAID));
		assertTrue(statuses.contains(OrderStatus.SHIPPED));
		assertTrue(statuses.contains(OrderStatus.DELIVERED));
		assertFalse(statuses.contains(OrderStatus.PLACED));
		assertFalse(statuses.contains(OrderStatus.CANCELLED));
	}

	// Verifies top products query uses counted statuses and a page size of five
	@Test
	void getTopProductsUsesCountedStatusesAndTopFiveCap() {
		List<TopProductResponse> expected = List.of(
				new TopProductResponse(UUID.randomUUID(), "Mouse", 12L),
				new TopProductResponse(UUID.randomUUID(), "Keyboard", 9L)
		);
		PageRequest topFive = PageRequest.of(0, 5);
		when(orderItemRepository.findTopProducts(AdminReportService.COUNTED_SALES_STATUSES, topFive))
				.thenReturn(expected);

		List<TopProductResponse> result = adminReportService.getTopProducts();

		assertEquals(expected, result);
		verify(orderItemRepository).findTopProducts(AdminReportService.COUNTED_SALES_STATUSES, topFive);
	}

	// Verifies vendor revenue query uses counted statuses
	@Test
	void getRevenueByVendorUsesCountedStatuses() {
		List<VendorRevenueResponse> expected = List.of(
				new VendorRevenueResponse(UUID.randomUUID(), "Tech Souq", new BigDecimal("125.500"))
		);
		when(orderItemRepository.findRevenueByVendor(AdminReportService.COUNTED_SALES_STATUSES))
				.thenReturn(expected);

		List<VendorRevenueResponse> result = adminReportService.getRevenueByVendor();

		assertEquals(expected, result);
		verify(orderItemRepository).findRevenueByVendor(AdminReportService.COUNTED_SALES_STATUSES);
	}

	// Verifies category revenue query uses counted statuses
	@Test
	void getRevenueByCategoryUsesCountedStatuses() {
		List<CategoryRevenueResponse> expected = List.of(
				new CategoryRevenueResponse(Category.ELECTRONICS, new BigDecimal("250.000"))
		);
		when(orderItemRepository.findRevenueByCategory(AdminReportService.COUNTED_SALES_STATUSES))
				.thenReturn(expected);

		List<CategoryRevenueResponse> result = adminReportService.getRevenueByCategory();

		assertEquals(expected, result);
		verify(orderItemRepository).findRevenueByCategory(AdminReportService.COUNTED_SALES_STATUSES);
	}

	// Verifies low-stock query uses threshold five so stock below five is returned
	@Test
	void getLowStockProductsUsesThresholdFive() {
		List<LowStockProductResponse> expected = List.of(
				new LowStockProductResponse(UUID.randomUUID(), "USB Cable", 4)
		);
		when(productRepository.findLowStockProducts(5)).thenReturn(expected);

		List<LowStockProductResponse> result = adminReportService.getLowStockProducts();

		assertEquals(expected, result);
		verify(productRepository).findLowStockProducts(5);
	}
}

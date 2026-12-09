package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.OrderResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.CustomerOrder;
import com.redstack_bazaar.Merge_and_Prey.Entities.OrderItem;
import com.redstack_bazaar.Merge_and_Prey.Entities.Product;
import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import com.redstack_bazaar.Merge_and_Prey.enums.OrderStatus;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.CustomerOrderRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

class OrderServiceTest {

	private AppUserRepository appUserRepository;
	private CustomerOrderRepository customerOrderRepository;
	private ProductRepository productRepository;
	private InvoiceService invoiceService;
	private OrderService orderService;

	// Initializes mocked repositories and the service under test.
	@BeforeEach
	void setUp() {
		appUserRepository = mock(AppUserRepository.class);
		customerOrderRepository = mock(CustomerOrderRepository.class);
		productRepository = mock(ProductRepository.class);
		invoiceService = mock(InvoiceService.class);
		orderService = new OrderService();
		setField(orderService, "appUserRepository", appUserRepository);
		setField(orderService, "customerOrderRepository", customerOrderRepository);
		setField(orderService, "productRepository", productRepository);
		setField(orderService, "invoiceService", invoiceService);
	}

	// Builds a sample product with a generated UUID and initial stock.
	private Product createProduct(String name, int stock) {
		AppUser vendorUser = new AppUser("Vendor", "vendor@redstack.om", "hash", Role.VENDOR, AuthProvider.LOCAL, true);
		vendorUser.setId(UUID.randomUUID());
		VendorProfile vendor = new VendorProfile("Shop", vendorUser);
		Product product = new Product(name, new BigDecimal("10.000"), stock, Category.ELECTRONICS, vendor);
		ReflectionTestUtils.setField(product, "id", UUID.randomUUID());
		return product;
	}

	// Builds a sample order with the given status and items.
	private CustomerOrder createOrder(OrderStatus status, OrderItem... items) {
		AppUser customer = new AppUser("Customer", "cust@redstack.om", "hash", Role.CUSTOMER, AuthProvider.LOCAL, true);
		customer.setId(UUID.randomUUID());
		CustomerOrder order = new CustomerOrder(customer);
		ReflectionTestUtils.setField(order, "id", UUID.randomUUID());
		order.setStatus(status);
		for (OrderItem item : items) {
			order.addItem(item);
		}
		return order;
	}

	// Verifies the full forward chain PLACED -> PAID -> SHIPPED -> DELIVERED without changing stock.
	@Test
	void fullNormalTransitionChainSucceedsWithoutRestoringStock() {
		Product product = createProduct("Keyboard", 5);
		CustomerOrder order = createOrder(OrderStatus.PLACED, new OrderItem(2, new BigDecimal("10.000"), product));

		when(customerOrderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));
		when(customerOrderRepository.save(order)).thenReturn(order);

		OrderResponse paid = orderService.updateOrderStatus(order.getId(), OrderStatus.PAID, Role.STAFF);
		assertEquals(OrderStatus.PAID, paid.status());

		OrderResponse shipped = orderService.updateOrderStatus(order.getId(), OrderStatus.SHIPPED, Role.ADMIN);
		assertEquals(OrderStatus.SHIPPED, shipped.status());

		OrderResponse delivered = orderService.updateOrderStatus(order.getId(), OrderStatus.DELIVERED, Role.STAFF);
		assertEquals(OrderStatus.DELIVERED, delivered.status());

		assertEquals(5, product.getStock());
		verify(productRepository, never()).findByIdForUpdate(any());
	}

	// Verifies skipped steps are rejected with InvalidOrderStatusTransitionException.
	@Test
	void skippedTransitionIsRejected() {
		Product product = createProduct("Mouse", 10);
		CustomerOrder order = createOrder(OrderStatus.PLACED, new OrderItem(1, new BigDecimal("10.000"), product));
		when(customerOrderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));

		assertThrows(OrderService.InvalidOrderStatusTransitionException.class,
				() -> orderService.updateOrderStatus(order.getId(), OrderStatus.SHIPPED, Role.STAFF));
		assertThrows(OrderService.InvalidOrderStatusTransitionException.class,
				() -> orderService.updateOrderStatus(order.getId(), OrderStatus.DELIVERED, Role.ADMIN));

		order.setStatus(OrderStatus.PAID);
		assertThrows(OrderService.InvalidOrderStatusTransitionException.class,
				() -> orderService.updateOrderStatus(order.getId(), OrderStatus.DELIVERED, Role.STAFF));

		verify(customerOrderRepository, never()).save(any());
	}

	// Verifies cancellation from PLACED restores stock once and rejects a second cancellation.
	@Test
	void cancelFromPlacedRestoresStockOnceAndRejectsSecondCancellation() {
		Product productA = createProduct("Item A", 8);
		Product productB = createProduct("Item B", 3);
		CustomerOrder order = createOrder(
				OrderStatus.PLACED,
				new OrderItem(2, new BigDecimal("10.000"), productA),
				new OrderItem(4, new BigDecimal("10.000"), productB));

		when(customerOrderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));
		when(productRepository.findByIdForUpdate(productA.getId())).thenReturn(Optional.of(productA));
		when(productRepository.findByIdForUpdate(productB.getId())).thenReturn(Optional.of(productB));
		when(customerOrderRepository.save(order)).thenReturn(order);

		OrderResponse cancelled = orderService.updateOrderStatus(order.getId(), OrderStatus.CANCELLED, Role.STAFF);

		assertEquals(OrderStatus.CANCELLED, cancelled.status());
		assertEquals(10, productA.getStock());
		assertEquals(7, productB.getStock());
		verify(productRepository, times(1)).save(productA);
		verify(productRepository, times(1)).save(productB);

		// Second cancellation must fail and leave stock untouched.
		assertThrows(OrderService.InvalidOrderStatusTransitionException.class,
				() -> orderService.updateOrderStatus(order.getId(), OrderStatus.CANCELLED, Role.ADMIN));
		assertEquals(10, productA.getStock());
		assertEquals(7, productB.getStock());
		verify(productRepository, times(1)).save(productA);
		verify(productRepository, times(1)).save(productB);
	}

	// Verifies cancellation from PAID restores stock.
	@Test
	void cancelFromPaidRestoresStock() {
		Product product = createProduct("Monitor", 4);
		CustomerOrder order = createOrder(OrderStatus.PAID, new OrderItem(3, new BigDecimal("10.000"), product));

		when(customerOrderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));
		when(productRepository.findByIdForUpdate(product.getId())).thenReturn(Optional.of(product));
		when(customerOrderRepository.save(order)).thenReturn(order);

		OrderResponse cancelled = orderService.updateOrderStatus(order.getId(), OrderStatus.CANCELLED, Role.ADMIN);

		assertEquals(OrderStatus.CANCELLED, cancelled.status());
		assertEquals(7, product.getStock());
	}

	// Verifies cancellation after shipping and transitions from terminal states are rejected.
	@Test
	void cancelAfterShippingAndTerminalTransitionsAreRejected() {
		Product product = createProduct("Desk", 5);
		CustomerOrder order = createOrder(OrderStatus.SHIPPED, new OrderItem(1, new BigDecimal("10.000"), product));
		when(customerOrderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));

		assertThrows(OrderService.InvalidOrderStatusTransitionException.class,
				() -> orderService.updateOrderStatus(order.getId(), OrderStatus.CANCELLED, Role.STAFF));

		order.setStatus(OrderStatus.DELIVERED);
		assertThrows(OrderService.InvalidOrderStatusTransitionException.class,
				() -> orderService.updateOrderStatus(order.getId(), OrderStatus.CANCELLED, Role.ADMIN));
		assertThrows(OrderService.InvalidOrderStatusTransitionException.class,
				() -> orderService.updateOrderStatus(order.getId(), OrderStatus.SHIPPED, Role.ADMIN));

		assertEquals(5, product.getStock());
		verify(productRepository, never()).findByIdForUpdate(any());
	}

	// Verifies missing order throws OrderNotFoundException.
	@Test
	void missingOrderThrowsOrderNotFound() {
		UUID missingId = UUID.randomUUID();
		when(customerOrderRepository.findByIdForUpdate(missingId)).thenReturn(Optional.empty());

		assertThrows(OrderService.OrderNotFoundException.class,
				() -> orderService.updateOrderStatus(missingId, OrderStatus.PAID, Role.STAFF));
	}

	// Verifies customers and vendors cannot update order status.
	@Test
	void nonStaffOrAdminRoleIsRejected() {
		UUID orderId = UUID.randomUUID();

		assertThrows(AccessDeniedException.class,
				() -> orderService.updateOrderStatus(orderId, OrderStatus.PAID, Role.CUSTOMER));
		assertThrows(AccessDeniedException.class,
				() -> orderService.updateOrderStatus(orderId, OrderStatus.PAID, Role.VENDOR));
		verify(customerOrderRepository, never()).findByIdForUpdate(any());
	}

	// Verifies cancellation fails with StockOverflowException and leaves status and stock unchanged when restocked to Integer.MAX_VALUE.
	@Test
	void cancelThrowsStockOverflowAndLeavesStateUnchangedAtMaxStock() {
		Product product = createProduct("Maxed Item", Integer.MAX_VALUE);
		CustomerOrder order = createOrder(OrderStatus.PLACED, new OrderItem(1, new BigDecimal("10.000"), product));

		when(customerOrderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));
		when(productRepository.findByIdForUpdate(product.getId())).thenReturn(Optional.of(product));

		assertThrows(OrderService.StockOverflowException.class,
				() -> orderService.updateOrderStatus(order.getId(), OrderStatus.CANCELLED, Role.STAFF));

		assertEquals(OrderStatus.PLACED, order.getStatus());
		assertEquals(Integer.MAX_VALUE, product.getStock());
		verify(productRepository, never()).save(any());
		verify(customerOrderRepository, never()).save(any());
	}

	// Verifies multi-item cancellation leaves all products' stock and order status unchanged if any item overflows.
	@Test
	void cancelMultiItemOverflowLeavesAllStockAndStatusUnchanged() {
		Product productA = createProduct("Normal Item", 10);
		Product productB = createProduct("Maxed Item", Integer.MAX_VALUE - 1);
		CustomerOrder order = createOrder(
				OrderStatus.PAID,
				new OrderItem(2, new BigDecimal("10.000"), productA),
				new OrderItem(2, new BigDecimal("10.000"), productB));

		when(customerOrderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));
		when(productRepository.findByIdForUpdate(productA.getId())).thenReturn(Optional.of(productA));
		when(productRepository.findByIdForUpdate(productB.getId())).thenReturn(Optional.of(productB));

		assertThrows(OrderService.StockOverflowException.class,
				() -> orderService.updateOrderStatus(order.getId(), OrderStatus.CANCELLED, Role.ADMIN));

		assertEquals(OrderStatus.PAID, order.getStatus());
		assertEquals(10, productA.getStock());
		assertEquals(Integer.MAX_VALUE - 1, productB.getStock());
		verify(productRepository, never()).save(any());
		verify(customerOrderRepository, never()).save(any());
	}

	// Verifies cancellation succeeds when restored stock reaches Integer.MAX_VALUE exactly.
	@Test
	void cancelSucceedsWhenRestoredStockEqualsMaxValue() {
		Product product = createProduct("Boundary Item", Integer.MAX_VALUE - 3);
		CustomerOrder order = createOrder(OrderStatus.PLACED, new OrderItem(3, new BigDecimal("10.000"), product));

		when(customerOrderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));
		when(productRepository.findByIdForUpdate(product.getId())).thenReturn(Optional.of(product));
		when(customerOrderRepository.save(order)).thenReturn(order);

		OrderResponse cancelled = orderService.updateOrderStatus(order.getId(), OrderStatus.CANCELLED, Role.STAFF);

		assertEquals(OrderStatus.CANCELLED, cancelled.status());
		assertEquals(Integer.MAX_VALUE, product.getStock());
		verify(productRepository, times(1)).save(product);
	}
}

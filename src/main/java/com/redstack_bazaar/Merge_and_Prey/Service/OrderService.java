package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.GenerateInvoiceRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceReferenceResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.OrderItemRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.OrderLineResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.OrderLookupResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.OrderResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.PlaceOrderRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.PlaceOrderResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.CustomerOrder;
import com.redstack_bazaar.Merge_and_Prey.Entities.OrderItem;
import com.redstack_bazaar.Merge_and_Prey.Entities.Product;
import com.redstack_bazaar.Merge_and_Prey.enums.OrderStatus;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.CustomerOrderRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class OrderService {

	private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_STATUS_TRANSITIONS = Map.of(
			OrderStatus.PLACED, EnumSet.of(OrderStatus.PAID, OrderStatus.CANCELLED),
			OrderStatus.PAID, EnumSet.of(OrderStatus.SHIPPED, OrderStatus.CANCELLED),
			OrderStatus.SHIPPED, EnumSet.of(OrderStatus.DELIVERED),
			OrderStatus.DELIVERED, EnumSet.noneOf(OrderStatus.class),
			OrderStatus.CANCELLED, EnumSet.noneOf(OrderStatus.class)
	);

	private static final Set<OrderStatus> UPDATABLE_STATUSES = ALLOWED_STATUS_TRANSITIONS.entrySet().stream()
			.filter(entry -> !entry.getValue().isEmpty())
			.map(Map.Entry::getKey)
			.collect(Collectors.toUnmodifiableSet());

	@Autowired
	private AppUserRepository appUserRepository;

	@Autowired
	private CustomerOrderRepository customerOrderRepository;

	@Autowired
	private ProductRepository productRepository;

	@Autowired
	private InvoiceService invoiceService;

	@Transactional
	public PlaceOrderResponse placeOrder(UUID customerId, Role customerRole, PlaceOrderRequest request) {
		if (customerRole != Role.CUSTOMER) {
			throw new AccessDeniedException("Only customers can place orders");
		}

		Optional<AppUser> customerResult = appUserRepository.findById(customerId);
		if (customerResult.isEmpty()) {
			throw new UserNotFoundException(customerId);
		}
		AppUser customer = customerResult.get();
		Map<UUID, Integer> requestedQuantities = combineDuplicateProducts(request.items());
		List<PreparedOrderItem> preparedItems = lockProductsAndCheckStock(requestedQuantities);

		CustomerOrder order = new CustomerOrder(customer);
		List<InvoiceLineItem> invoiceLines = new ArrayList<>();

		for (PreparedOrderItem preparedItem : preparedItems) {
			Product product = preparedItem.product();
			int quantity = preparedItem.quantity();
			BigDecimal unitPrice = product.getPrice();

			order.addItem(new OrderItem(quantity, unitPrice, product));
			product.setStock(product.getStock() - quantity);
			productRepository.save(product);

			invoiceLines.add(new InvoiceLineItem(product.getName(), product.getCategory(), quantity, unitPrice));
		}

		CustomerOrder savedOrder = customerOrderRepository.saveAndFlush(order);
		InvoiceResponse invoice = invoiceService.generateInvoiceForOrder(
				new GenerateInvoiceRequest(savedOrder.getId(), invoiceLines));

		OrderResponse orderResponse = createOrderResponse(savedOrder, savedOrder.getItems());
		InvoiceReferenceResponse invoiceResponse = new InvoiceReferenceResponse(invoice.id(), invoice.invoiceNumber());
		return new PlaceOrderResponse(orderResponse, invoiceResponse);
	}

	@Transactional(readOnly = true)
	public List<OrderResponse> getOrders(UUID requesterId, Role requesterRole) {
		List<CustomerOrder> orders;
		if (requesterRole == Role.ADMIN) {
			orders = customerOrderRepository.findAllWithItemsAndProducts();
		} else if (requesterRole == Role.CUSTOMER) {
			orders = customerOrderRepository.findAllByCustomerIdWithItems(requesterId);
		} else if (requesterRole == Role.VENDOR) {
			orders = customerOrderRepository.findAllForVendor(requesterId);
		} else {
			throw new AccessDeniedException("You do not have permission to view orders");
		}

		List<OrderResponse> responses = new ArrayList<>();
		for (CustomerOrder order : orders) {
			List<OrderItem> visibleItems = getVisibleItems(order, requesterId, requesterRole);
			responses.add(createOrderResponse(order, visibleItems));
		}
		return responses;
	}

	@Transactional(readOnly = true)
	public OrderResponse getOrder(UUID orderId, UUID requesterId, Role requesterRole) {
		if (requesterRole != Role.ADMIN && requesterRole != Role.CUSTOMER && requesterRole != Role.VENDOR) {
			throw new AccessDeniedException("You do not have permission to view orders");
		}

		Optional<CustomerOrder> orderResult = customerOrderRepository.findByIdWithItems(orderId);
		if (orderResult.isEmpty()) {
			throw new OrderNotFoundException(orderId);
		}
		CustomerOrder order = orderResult.get();
		List<OrderItem> visibleItems = getVisibleItems(order, requesterId, requesterRole);

		if (requesterRole == Role.CUSTOMER && !order.getCustomer().getId().equals(requesterId)) {
			throw new OrderNotFoundException(orderId);
		}
		if (requesterRole == Role.VENDOR && visibleItems.isEmpty()) {
			throw new OrderNotFoundException(orderId);
		}
		return createOrderResponse(order, visibleItems);
	}

	@Transactional(readOnly = true)
	public List<OrderLookupResponse> getUpdatableOrders(Role requesterRole) {
		if (requesterRole != Role.STAFF && requesterRole != Role.ADMIN) {
			throw new AccessDeniedException("Only staff or admins can look up orders for status updates");
		}
		return customerOrderRepository.findUpdatableOrders(UPDATABLE_STATUSES);
	}

	// Enforces allowed order status transitions under a row lock and restores stock once on cancellation.
	@Transactional
	public OrderResponse updateOrderStatus(UUID orderId, OrderStatus targetStatus, Role requesterRole) {
		if (requesterRole != Role.STAFF && requesterRole != Role.ADMIN) {
			throw new AccessDeniedException("Only staff or admins can update order status");
		}

		CustomerOrder order = customerOrderRepository.findByIdForUpdate(orderId)
				.orElseThrow(() -> new OrderNotFoundException(orderId));

		validateStatusTransition(order.getStatus(), targetStatus);

		if (targetStatus == OrderStatus.CANCELLED) {
			restoreOrderStock(order.getItems());
		}

		order.setStatus(targetStatus);
		CustomerOrder savedOrder = customerOrderRepository.save(order);
		return createOrderResponse(savedOrder, savedOrder.getItems());
	}

	// Checks whether transitioning from currentStatus to targetStatus is permitted.
	private void validateStatusTransition(OrderStatus currentStatus, OrderStatus targetStatus) {
		Set<OrderStatus> allowed = ALLOWED_STATUS_TRANSITIONS.getOrDefault(currentStatus, Set.of());
		if (!allowed.contains(targetStatus)) {
			throw new InvalidOrderStatusTransitionException(currentStatus, targetStatus);
		}
	}

	// Restores product stock for cancelled order items using sorted pessimistic locks.
	private void restoreOrderStock(List<OrderItem> items) {
		Map<UUID, Integer> quantitiesByProduct = new LinkedHashMap<>();
		for (OrderItem item : items) {
			UUID productId = item.getProduct().getId();
			int itemQuantity = item.getQuantity();
			Integer existing = quantitiesByProduct.get(productId);
			if (existing == null) {
				quantitiesByProduct.put(productId, itemQuantity);
			} else {
				if (itemQuantity > Integer.MAX_VALUE - existing) {
					throw new StockOverflowException(productId, existing, itemQuantity);
				}
				quantitiesByProduct.put(productId, existing + itemQuantity);
			}
		}

		List<UUID> productIds = new ArrayList<>(quantitiesByProduct.keySet());
		Collections.sort(productIds);

		// Lock and validate all products before mutating any stock so overflow leaves state untouched.
		Map<Product, Integer> updatedStocks = new LinkedHashMap<>();
		for (UUID productId : productIds) {
			Product product = productRepository.findByIdForUpdate(productId)
					.orElseThrow(() -> new ProductNotFoundException(productId));
			int quantityToRestore = quantitiesByProduct.get(productId);
			if ((long) product.getStock() + quantityToRestore > Integer.MAX_VALUE) {
				throw new StockOverflowException(productId, product.getStock(), quantityToRestore);
			}
			updatedStocks.put(product, product.getStock() + quantityToRestore);
		}

		for (Map.Entry<Product, Integer> entry : updatedStocks.entrySet()) {
			Product product = entry.getKey();
			product.setStock(entry.getValue());
			productRepository.save(product);
		}
	}

	private Map<UUID, Integer> combineDuplicateProducts(List<OrderItemRequest> requestedItems) {
		// Combine duplicate product IDs before checking inventory.
		Map<UUID, Integer> quantitiesByProduct = new LinkedHashMap<>();
		for (OrderItemRequest item : requestedItems) {
			UUID productId = item.productId();
			int quantity = item.quantity();
			Integer currentQuantity = quantitiesByProduct.get(productId);

			if (currentQuantity == null) {
				quantitiesByProduct.put(productId, quantity);
			} else {
				if (quantity > Integer.MAX_VALUE - currentQuantity) {
					throw new InvalidOrderRequestException("Combined quantity exceeds the maximum for product " + productId);
				}
				quantitiesByProduct.put(productId, currentQuantity + quantity);
			}
		}
		return quantitiesByProduct;
	}

	private List<PreparedOrderItem> lockProductsAndCheckStock(Map<UUID, Integer> requestedQuantities) {
		List<UUID> productIds = new ArrayList<>(requestedQuantities.keySet());
		// Lock rows in the same order across checkouts to reduce deadlock risk.
		Collections.sort(productIds);

		Map<UUID, Product> lockedProducts = new LinkedHashMap<>();
		for (UUID productId : productIds) {
			int quantity = requestedQuantities.get(productId);
			Optional<Product> productResult = productRepository.findByIdForUpdate(productId);
			if (productResult.isEmpty()) {
				throw new ProductNotFoundException(productId);
			}
			Product product = productResult.get();

			if (product.getStock() < quantity) {
				throw new InsufficientStockException(productId, quantity, product.getStock());
			}
			lockedProducts.put(productId, product);
		}

		List<PreparedOrderItem> preparedItems = new ArrayList<>();
		for (Map.Entry<UUID, Integer> entry : requestedQuantities.entrySet()) {
			Product product = lockedProducts.get(entry.getKey());
			preparedItems.add(new PreparedOrderItem(product, entry.getValue()));
		}
		return preparedItems;
	}

	private List<OrderItem> getVisibleItems(CustomerOrder order, UUID requesterId, Role requesterRole) {
		if (requesterRole == Role.ADMIN) {
			return order.getItems();
		}

		if (requesterRole == Role.CUSTOMER) {
			if (order.getCustomer().getId().equals(requesterId)) {
				return order.getItems();
			}
			return List.of();
		}

		List<OrderItem> visibleItems = new ArrayList<>();
		for (OrderItem item : order.getItems()) {
			UUID vendorUserId = item.getProduct().getVendor().getUser().getId();
			if (vendorUserId.equals(requesterId)) {
				visibleItems.add(item);
			}
		}
		return visibleItems;
	}

	private OrderResponse createOrderResponse(CustomerOrder order, List<OrderItem> items) {
		List<OrderLineResponse> lineResponses = new ArrayList<>();
		BigDecimal total = BigDecimal.ZERO;

		for (OrderItem item : items) {
			Product product = item.getProduct();
			BigDecimal lineTotal = item.lineTotal();
			total = total.add(lineTotal);
			lineResponses.add(new OrderLineResponse(product.getId(), product.getName(), item.getQuantity(), item.getUnitPrice(), lineTotal));
		}

		return new OrderResponse(order.getId(), order.getStatus(), order.getPlacedAt(), total, lineResponses);
	}

	private record PreparedOrderItem(Product product, int quantity) {
	}

	//Exceptions

	public static class UserNotFoundException extends RuntimeException {

		public UserNotFoundException(UUID userId) {
			super("Customer not found: " + userId);
		}
	}

	public static class ProductNotFoundException extends RuntimeException {

		public ProductNotFoundException(UUID productId) {
			super("Product not found: " + productId);
		}
	}

	public static class OrderNotFoundException extends RuntimeException {

		public OrderNotFoundException(UUID orderId) {
			super("Order not found: " + orderId);
		}
	}

	public static class InsufficientStockException extends RuntimeException {

		public InsufficientStockException(UUID productId, int requested, int available) {
			super("Insufficient stock for product " + productId + ": requested " + requested + ", available " + available);
		}
	}

	public static class InvalidOrderRequestException extends RuntimeException {

		public InvalidOrderRequestException(String message) {
			super(message);
		}
	}

	// Thrown when an order status transition violates the workflow rules.
	public static class InvalidOrderStatusTransitionException extends RuntimeException {

		public InvalidOrderStatusTransitionException(OrderStatus currentStatus, OrderStatus targetStatus) {
			super("Invalid order status transition from " + currentStatus + " to " + targetStatus);
		}
	}

	// Thrown when restoring stock on cancellation would exceed Integer.MAX_VALUE.
	public static class StockOverflowException extends RuntimeException {

		public StockOverflowException(UUID productId, int currentStock, int restoreQuantity) {
			super("Cannot cancel order: restoring " + restoreQuantity + " units for product " + productId
					+ " with stock " + currentStock + " would exceed the maximum stock limit of " + Integer.MAX_VALUE);
		}
	}
}

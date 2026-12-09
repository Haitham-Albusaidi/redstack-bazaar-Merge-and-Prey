package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.DTO.ApiErrorResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.OrderLookupResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.OrderResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.OrderStatusUpdateRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.PlaceOrderRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.PlaceOrderResponse;
import com.redstack_bazaar.Merge_and_Prey.Service.OrderService;
import com.redstack_bazaar.Merge_and_Prey.security.AppUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

	@Autowired
	private OrderService orderService;

	@PostMapping
	public ResponseEntity<PlaceOrderResponse> placeOrder(
			@Valid @RequestBody PlaceOrderRequest request,
			@AuthenticationPrincipal AppUserPrincipal principal) {
		PlaceOrderResponse response = orderService.placeOrder(
				principal.getId(), principal.getRole(), request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@GetMapping
	public ResponseEntity<List<OrderResponse>> getOrders(
			@AuthenticationPrincipal AppUserPrincipal principal) {
		return ResponseEntity.ok(orderService.getOrders(principal.getId(), principal.getRole()));
	}

	@GetMapping("/updatable")
	@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
	public List<OrderLookupResponse> getUpdatableOrders(@AuthenticationPrincipal AppUserPrincipal principal) {
		return orderService.getUpdatableOrders(principal.getRole());
	}

	@GetMapping("/{orderId}")
	public ResponseEntity<OrderResponse> getOrder(
			@PathVariable UUID orderId,
			@AuthenticationPrincipal AppUserPrincipal principal) {
		OrderResponse response = orderService.getOrder(orderId, principal.getId(), principal.getRole());
		return ResponseEntity.ok(response);
	}

	// Updates an order status for staff or admins and returns the updated order DTO.
	@PatchMapping("/{id}/status")
	@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
	public ResponseEntity<OrderResponse> updateOrderStatus(
			@PathVariable UUID id,
			@Valid @RequestBody OrderStatusUpdateRequest request,
			@AuthenticationPrincipal AppUserPrincipal principal) {
		OrderResponse response = orderService.updateOrderStatus(id, request.status(), principal.getRole());
		return ResponseEntity.ok(response);
	}

	@ExceptionHandler(OrderService.ProductNotFoundException.class)
	public ResponseEntity<ApiErrorResponse> handleProductNotFound(
			OrderService.ProductNotFoundException exception,
			HttpServletRequest request) {
		return error(HttpStatus.NOT_FOUND, exception.getMessage(), request);
	}

	@ExceptionHandler({OrderService.OrderNotFoundException.class, OrderService.UserNotFoundException.class})
	public ResponseEntity<ApiErrorResponse> handleNotFound(
			RuntimeException exception,
			HttpServletRequest request) {
		return error(HttpStatus.NOT_FOUND, exception.getMessage(), request);
	}

	@ExceptionHandler(OrderService.InsufficientStockException.class)
	public ResponseEntity<ApiErrorResponse> handleInsufficientStock(
			OrderService.InsufficientStockException exception,
			HttpServletRequest request) {
		return error(HttpStatus.CONFLICT, exception.getMessage(), request);
	}

	// Returns 409 when cancelling an order would overflow a product's stock count.
	@ExceptionHandler(OrderService.StockOverflowException.class)
	public ResponseEntity<ApiErrorResponse> handleStockOverflow(
			OrderService.StockOverflowException exception,
			HttpServletRequest request) {
		return error(HttpStatus.CONFLICT, exception.getMessage(), request);
	}

	@ExceptionHandler(OrderService.InvalidOrderRequestException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidOrder(
			OrderService.InvalidOrderRequestException exception, HttpServletRequest request) {
		return error(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
	}

	// Returns 400 when the requested order status transition is not allowed.
	@ExceptionHandler(OrderService.InvalidOrderStatusTransitionException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidStatusTransition(
			OrderService.InvalidOrderStatusTransitionException exception, HttpServletRequest request) {
		return error(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
	}

	private ResponseEntity<ApiErrorResponse> error(HttpStatus status, String message, HttpServletRequest request) {
		ApiErrorResponse response = new ApiErrorResponse(status.value(), message, request.getRequestURI(), Map.of());
		return ResponseEntity.status(status).body(response);
	}
}

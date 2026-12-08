package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.DTO.ApiErrorResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.OrderResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.PlaceOrderRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.PlaceOrderResponse;
import com.redstack_bazaar.Merge_and_Prey.Service.OrderService;
import com.redstack_bazaar.Merge_and_Prey.security.AppUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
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

	private final OrderService orderService;

	public OrderController(OrderService orderService) {
		this.orderService = orderService;
	}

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

	@GetMapping("/{orderId}")
	public ResponseEntity<OrderResponse> getOrder(
			@PathVariable UUID orderId,
			@AuthenticationPrincipal AppUserPrincipal principal) {
		OrderResponse response = orderService.getOrder(orderId, principal.getId(), principal.getRole());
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

	@ExceptionHandler(OrderService.InvalidOrderRequestException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidOrder(
			OrderService.InvalidOrderRequestException exception, HttpServletRequest request) {
		return error(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
	}

	private ResponseEntity<ApiErrorResponse> error(HttpStatus status, String message, HttpServletRequest request) {
		ApiErrorResponse response = new ApiErrorResponse(status.value(), message, request.getRequestURI(), Map.of());
		return ResponseEntity.status(status).body(response);
	}
}

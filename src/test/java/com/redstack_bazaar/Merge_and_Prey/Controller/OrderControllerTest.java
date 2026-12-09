package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.Config.SecurityConfig;
import com.redstack_bazaar.Merge_and_Prey.DTO.OrderLookupResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.OrderResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Service.OrderService;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.OrderStatus;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.security.AppUserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderController.class)
@Import(SecurityConfig.class)
class OrderControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private OrderService orderService;

	@MockitoBean
	private UserDetailsService userDetailsService;

	// Builds an HTTP Basic authorization header.
	private String basic(String email, String password) {
		String token = Base64.getEncoder().encodeToString((email + ":" + password).getBytes(StandardCharsets.UTF_8));
		return "Basic " + token;
	}

	// Stubs UserDetailsService for a user with the given email and role.
	private void mockUser(String email, Role role) {
		AppUser user = new AppUser("Test User", email, passwordEncoder.encode("secret123"), role, AuthProvider.LOCAL, true);
		user.setId(UUID.randomUUID());
		when(userDetailsService.loadUserByUsername(email)).thenReturn(new AppUserPrincipal(user));
	}

	@Test
	void orderLookupReturnsOnlyStatusMetadataToAuthorizedRoles() throws Exception {
		UUID id = UUID.randomUUID();
		mockUser("staff@redstack.om", Role.STAFF);
		mockUser("customer@redstack.om", Role.CUSTOMER);
		when(orderService.getUpdatableOrders(Role.STAFF))
				.thenReturn(List.of(new OrderLookupResponse(id, OrderStatus.PLACED, LocalDateTime.of(2026, 12, 9, 10, 0), "Sara Ahmed")));

		mockMvc.perform(get("/api/orders/updatable")
						.header(HttpHeaders.AUTHORIZATION, basic("staff@redstack.om", "secret123")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(id.toString()))
				.andExpect(jsonPath("$[0].status").value("PLACED"))
				.andExpect(jsonPath("$[0].customerName").value("Sara Ahmed"))
				.andExpect(jsonPath("$[0].items").doesNotExist());
		mockMvc.perform(get("/api/orders/updatable")
						.header(HttpHeaders.AUTHORIZATION, basic("customer@redstack.om", "secret123")))
				.andExpect(status().isForbidden());
	}

	// Verifies staff can update an order status.
	@Test
	void staffCanUpdateOrderStatus() throws Exception {
		mockUser("staff@redstack.om", Role.STAFF);
		UUID orderId = UUID.randomUUID();
		when(orderService.updateOrderStatus(orderId, OrderStatus.PAID, Role.STAFF))
				.thenReturn(new OrderResponse(orderId, OrderStatus.PAID, LocalDateTime.now(), new BigDecimal("25.000"), List.of()));

		mockMvc.perform(patch("/api/orders/" + orderId + "/status")
						.header(HttpHeaders.AUTHORIZATION, basic("staff@redstack.om", "secret123"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"PAID\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(orderId.toString()))
				.andExpect(jsonPath("$.status").value("PAID"));
	}

	// Verifies admin can cancel an order.
	@Test
	void adminCanCancelOrder() throws Exception {
		mockUser("admin@redstack.om", Role.ADMIN);
		UUID orderId = UUID.randomUUID();
		when(orderService.updateOrderStatus(orderId, OrderStatus.CANCELLED, Role.ADMIN))
				.thenReturn(new OrderResponse(orderId, OrderStatus.CANCELLED, LocalDateTime.now(), new BigDecimal("25.000"), List.of()));

		mockMvc.perform(patch("/api/orders/" + orderId + "/status")
						.header(HttpHeaders.AUTHORIZATION, basic("admin@redstack.om", "secret123"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"CANCELLED\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CANCELLED"));
	}

	// Verifies customer and vendor roles receive 403 Forbidden.
	@Test
	void customerAndVendorCannotUpdateOrderStatus() throws Exception {
		UUID orderId = UUID.randomUUID();

		mockUser("customer@redstack.om", Role.CUSTOMER);
		mockMvc.perform(patch("/api/orders/" + orderId + "/status")
						.header(HttpHeaders.AUTHORIZATION, basic("customer@redstack.om", "secret123"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"PAID\"}"))
				.andExpect(status().isForbidden());

		mockUser("vendor@redstack.om", Role.VENDOR);
		mockMvc.perform(patch("/api/orders/" + orderId + "/status")
						.header(HttpHeaders.AUTHORIZATION, basic("vendor@redstack.om", "secret123"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"PAID\"}"))
				.andExpect(status().isForbidden());
	}

	// Verifies unauthenticated requests receive 401 Unauthorized.
	@Test
	void unauthenticatedRequestReturns401() throws Exception {
		mockMvc.perform(patch("/api/orders/" + UUID.randomUUID() + "/status")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"PAID\"}"))
				.andExpect(status().isUnauthorized());
	}

	// Verifies missing order returns 404 Not Found.
	@Test
	void missingOrderReturns404() throws Exception {
		mockUser("staff@redstack.om", Role.STAFF);
		UUID orderId = UUID.randomUUID();
		when(orderService.updateOrderStatus(orderId, OrderStatus.PAID, Role.STAFF))
				.thenThrow(new OrderService.OrderNotFoundException(orderId));

		mockMvc.perform(patch("/api/orders/" + orderId + "/status")
						.header(HttpHeaders.AUTHORIZATION, basic("staff@redstack.om", "secret123"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"PAID\"}"))
				.andExpect(status().isNotFound());
	}

	// Verifies invalid transition returns 400 Bad Request.
	@Test
	void invalidTransitionReturns400() throws Exception {
		mockUser("staff@redstack.om", Role.STAFF);
		UUID orderId = UUID.randomUUID();
		when(orderService.updateOrderStatus(orderId, OrderStatus.DELIVERED, Role.STAFF))
				.thenThrow(new OrderService.InvalidOrderStatusTransitionException(OrderStatus.PLACED, OrderStatus.DELIVERED));

		mockMvc.perform(patch("/api/orders/" + orderId + "/status")
						.header(HttpHeaders.AUTHORIZATION, basic("staff@redstack.om", "secret123"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"DELIVERED\"}"))
				.andExpect(status().isBadRequest());
	}

	// Verifies null status in request body returns 400 Bad Request.
	@Test
	void nullStatusReturns400() throws Exception {
		mockUser("staff@redstack.om", Role.STAFF);
		UUID orderId = UUID.randomUUID();

		mockMvc.perform(patch("/api/orders/" + orderId + "/status")
						.header(HttpHeaders.AUTHORIZATION, basic("staff@redstack.om", "secret123"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isBadRequest());
	}

	// Verifies stock overflow on cancellation returns 409 Conflict with a clear message.
	@Test
	void stockOverflowOnCancelReturns409() throws Exception {
		mockUser("admin@redstack.om", Role.ADMIN);
		UUID orderId = UUID.randomUUID();
		UUID productId = UUID.randomUUID();
		when(orderService.updateOrderStatus(orderId, OrderStatus.CANCELLED, Role.ADMIN))
				.thenThrow(new OrderService.StockOverflowException(productId, Integer.MAX_VALUE, 1));

		mockMvc.perform(patch("/api/orders/" + orderId + "/status")
						.header(HttpHeaders.AUTHORIZATION, basic("admin@redstack.om", "secret123"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"CANCELLED\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.message").isNotEmpty());
	}
}

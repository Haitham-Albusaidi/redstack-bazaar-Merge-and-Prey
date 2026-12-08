package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.Config.SecurityConfig;
import com.redstack_bazaar.Merge_and_Prey.DTO.CategoryRevenueResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.LowStockProductResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.TopProductResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.VendorRevenueResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Service.AdminReportService;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.security.AppUserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminReportController.class)
@Import(SecurityConfig.class)
class AdminReportControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private AdminReportService adminReportService;

	@MockitoBean
	private UserDetailsService userDetailsService;

	// Builds an HTTP Basic authorization header
	private String basic(String email, String password) {
		String token = Base64.getEncoder().encodeToString((email + ":" + password).getBytes(StandardCharsets.UTF_8));
		return "Basic " + token;
	}

	// Stubs UserDetailsService for a user with the given email and role
	private void mockUser(String email, Role role) {
		AppUser user = new AppUser("Test User", email, passwordEncoder.encode("secret123"), role, AuthProvider.LOCAL, true);
		user.setId(UUID.randomUUID());
		when(userDetailsService.loadUserByUsername(email)).thenReturn(new AppUserPrincipal(user));
	}

	// Verifies an admin can fetch the top five products report
	@Test
	void adminCanGetTopProducts() throws Exception {
		mockUser("admin@redstack.om", Role.ADMIN);
		UUID productId = UUID.randomUUID();
		when(adminReportService.getTopProducts()).thenReturn(List.of(
				new TopProductResponse(productId, "Wireless Mouse", 15L)
		));

		mockMvc.perform(get("/api/admin/reports/top-products")
						.header(HttpHeaders.AUTHORIZATION, basic("admin@redstack.om", "secret123")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].productId").value(productId.toString()))
				.andExpect(jsonPath("$[0].name").value("Wireless Mouse"))
				.andExpect(jsonPath("$[0].unitsSold").value(15));
	}

	// Verifies an admin can fetch revenue grouped by vendor
	@Test
	void adminCanGetRevenueByVendor() throws Exception {
		mockUser("admin@redstack.om", Role.ADMIN);
		UUID vendorId = UUID.randomUUID();
		when(adminReportService.getRevenueByVendor()).thenReturn(List.of(
				new VendorRevenueResponse(vendorId, "Muscat Tech", new BigDecimal("199.500"))
		));

		mockMvc.perform(get("/api/admin/reports/revenue-by-vendor")
						.header(HttpHeaders.AUTHORIZATION, basic("admin@redstack.om", "secret123")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].vendorId").value(vendorId.toString()))
				.andExpect(jsonPath("$[0].shopName").value("Muscat Tech"))
				.andExpect(jsonPath("$[0].revenue").value(199.5));
	}

	// Verifies an admin can fetch revenue grouped by category
	@Test
	void adminCanGetRevenueByCategory() throws Exception {
		mockUser("admin@redstack.om", Role.ADMIN);
		when(adminReportService.getRevenueByCategory()).thenReturn(List.of(
				new CategoryRevenueResponse(Category.ELECTRONICS, new BigDecimal("300.000"))
		));

		mockMvc.perform(get("/api/admin/reports/revenue-by-category")
						.header(HttpHeaders.AUTHORIZATION, basic("admin@redstack.om", "secret123")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].category").value("ELECTRONICS"))
				.andExpect(jsonPath("$[0].revenue").value(300.0));
	}

	// Verifies an admin can fetch low-stock products
	@Test
	void adminCanGetLowStockProducts() throws Exception {
		mockUser("admin@redstack.om", Role.ADMIN);
		UUID productId = UUID.randomUUID();
		when(adminReportService.getLowStockProducts()).thenReturn(List.of(
				new LowStockProductResponse(productId, "Lamp", 4)
		));

		mockMvc.perform(get("/api/admin/reports/low-stock")
						.header(HttpHeaders.AUTHORIZATION, basic("admin@redstack.om", "secret123")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].productId").value(productId.toString()))
				.andExpect(jsonPath("$[0].name").value("Lamp"))
				.andExpect(jsonPath("$[0].stock").value(4));
	}

	// Verifies non-admin users receive 403 Forbidden on all report endpoints
	@Test
	void nonAdminGets403OnAllReportEndpoints() throws Exception {
		mockUser("customer@redstack.om", Role.CUSTOMER);
		mockUser("staff@redstack.om", Role.STAFF);
		mockUser("vendor@redstack.om", Role.VENDOR);

		String[] endpoints = {
				"/api/admin/reports/top-products",
				"/api/admin/reports/revenue-by-vendor",
				"/api/admin/reports/revenue-by-category",
				"/api/admin/reports/low-stock"
		};

		for (String endpoint : endpoints) {
			mockMvc.perform(get(endpoint)
							.header(HttpHeaders.AUTHORIZATION, basic("customer@redstack.om", "secret123")))
					.andExpect(status().isForbidden());
			mockMvc.perform(get(endpoint)
							.header(HttpHeaders.AUTHORIZATION, basic("staff@redstack.om", "secret123")))
					.andExpect(status().isForbidden());
			mockMvc.perform(get(endpoint)
							.header(HttpHeaders.AUTHORIZATION, basic("vendor@redstack.om", "secret123")))
					.andExpect(status().isForbidden());
		}
	}

	// Verifies unauthenticated requests receive 401 Unauthorized
	@Test
	void unauthenticatedGets401() throws Exception {
		mockMvc.perform(get("/api/admin/reports/top-products"))
				.andExpect(status().isUnauthorized());
	}
}

package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.Config.SecurityConfig;
import com.redstack_bazaar.Merge_and_Prey.DTO.UserResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.VendorResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Service.AdminService;
import com.redstack_bazaar.Merge_and_Prey.Service.AuthService;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
import com.redstack_bazaar.Merge_and_Prey.security.AppUserPrincipal;
import org.junit.jupiter.api.BeforeEach;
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

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminController.class)
@Import(SecurityConfig.class)
class AdminControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private AdminService adminService;

	@MockitoBean
	private UserDetailsService userDetailsService;

	private final UUID adminId = UUID.randomUUID();
	private final UUID targetId = UUID.randomUUID();

	// Registers one admin and one customer that can log in with HTTP Basic
	@BeforeEach
	void setUp() {
		AppUser admin = new AppUser("Admin", "admin@redstack.om", passwordEncoder.encode("admin-pass"), Role.ADMIN, AuthProvider.LOCAL, true);
		admin.setId(adminId);
		AppUser customer = new AppUser("Sara", "sara@redstack.om", passwordEncoder.encode("sara-pass"), Role.CUSTOMER, AuthProvider.LOCAL, true);
		customer.setId(UUID.randomUUID());
		when(userDetailsService.loadUserByUsername("admin@redstack.om")).thenReturn(new AppUserPrincipal(admin));
		when(userDetailsService.loadUserByUsername("sara@redstack.om")).thenReturn(new AppUserPrincipal(customer));
	}

	// Builds an HTTP Basic header
	private String basic(String email, String password) {
		String token = Base64.getEncoder().encodeToString((email + ":" + password).getBytes(StandardCharsets.UTF_8));
		return "Basic " + token;
	}

	@Test
	void adminCanListAccountsAndVendorShops() throws Exception {
		when(adminService.getUsers()).thenReturn(List.of(new UserResponse(targetId, "Sara", "sara@redstack.om", Role.CUSTOMER, null)));
		when(adminService.getVendors()).thenReturn(List.of(new VendorResponse(targetId, "Sara's shop", VendorStatus.PENDING, adminId, "sara@redstack.om")));
		String admin = basic("admin@redstack.om", "admin-pass");

		mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, admin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(targetId.toString()));
		mockMvc.perform(get("/api/admin/vendors").header(HttpHeaders.AUTHORIZATION, admin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].shopName").value("Sara's shop"));
		mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, basic("sara@redstack.om", "sara-pass")))
				.andExpect(status().isForbidden());
	}

	@Test
	void accountDeletionIsAdminOnlyAndReturnsConflictForReferencedAccounts() throws Exception {
		mockMvc.perform(delete("/api/admin/users/{id}", targetId)
						.header(HttpHeaders.AUTHORIZATION, basic("sara@redstack.om", "sara-pass")))
				.andExpect(status().isForbidden());
		verify(adminService, never()).deleteAccount(any());

		String admin = basic("admin@redstack.om", "admin-pass");
		mockMvc.perform(delete("/api/admin/users/{id}", targetId).header(HttpHeaders.AUTHORIZATION, admin))
				.andExpect(status().isNoContent());
		doThrow(new AdminService.AccountInUseException(new IllegalStateException()))
				.when(adminService).deleteAccount(targetId);
		mockMvc.perform(delete("/api/admin/users/{id}", targetId).header(HttpHeaders.AUTHORIZATION, admin))
				.andExpect(status().isConflict());
	}

	@Test
	void anonymousGets401Json() throws Exception {
		mockMvc.perform(patch("/api/admin/users/{id}/role", targetId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\":\"STAFF\"}"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.path").value("/api/admin/users/" + targetId + "/role"));

		verify(adminService, never()).changeRole(any(), any(), any());
	}

	@Test
	void customerGets403Json() throws Exception {
		mockMvc.perform(patch("/api/admin/vendors/{id}/status", targetId)
						.header(HttpHeaders.AUTHORIZATION, basic("sara@redstack.om", "sara-pass"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"APPROVED\"}"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.status").value(403));

		verify(adminService, never()).changeVendorStatus(any(), any());
	}

	@Test
	void adminChangesRole() throws Exception {
		when(adminService.changeRole(adminId, targetId, Role.STAFF))
				.thenReturn(new UserResponse(targetId, "Sara", "sara@redstack.om", Role.STAFF, null));

		mockMvc.perform(patch("/api/admin/users/{id}/role", targetId)
						.header(HttpHeaders.AUTHORIZATION, basic("admin@redstack.om", "admin-pass"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\":\"STAFF\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("STAFF"));
	}

	@Test
	void adminApprovesVendor() throws Exception {
		when(adminService.changeVendorStatus(targetId, VendorStatus.APPROVED))
				.thenReturn(new VendorResponse(targetId, "Salim Toys", VendorStatus.APPROVED, UUID.randomUUID(), "salim@redstack.om"));

		mockMvc.perform(patch("/api/admin/vendors/{id}/status", targetId)
						.header(HttpHeaders.AUTHORIZATION, basic("admin@redstack.om", "admin-pass"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"APPROVED\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APPROVED"));
	}

	@Test
	void missingRoleReturns400() throws Exception {
		mockMvc.perform(patch("/api/admin/users/{id}/role", targetId)
						.header(HttpHeaders.AUTHORIZATION, basic("admin@redstack.om", "admin-pass"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void unknownUserReturns404() throws Exception {
		when(adminService.changeRole(eq(adminId), eq(targetId), any()))
				.thenThrow(new AuthService.UserNotFoundException(targetId));

		mockMvc.perform(patch("/api/admin/users/{id}/role", targetId)
						.header(HttpHeaders.AUTHORIZATION, basic("admin@redstack.om", "admin-pass"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\":\"STAFF\"}"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));
	}

	@Test
	void unknownVendorReturns404() throws Exception {
		when(adminService.changeVendorStatus(targetId, VendorStatus.BLOCKED))
				.thenThrow(new AdminService.VendorNotFoundException(targetId));

		mockMvc.perform(patch("/api/admin/vendors/{id}/status", targetId)
						.header(HttpHeaders.AUTHORIZATION, basic("admin@redstack.om", "admin-pass"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"BLOCKED\"}"))
				.andExpect(status().isNotFound());
	}
}

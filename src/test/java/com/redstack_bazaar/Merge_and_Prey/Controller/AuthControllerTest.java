package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.Config.SecurityConfig;
import com.redstack_bazaar.Merge_and_Prey.DTO.SignupRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.UserResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Service.AuthService;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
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

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private AuthService authService;

	@MockitoBean
	private UserDetailsService userDetailsService;

	// Builds an HTTP Basic header
	private String basic(String email, String password) {
		String token = Base64.getEncoder().encodeToString((email + ":" + password).getBytes(StandardCharsets.UTF_8));
		return "Basic " + token;
	}

	@Test
	void signupIsPublicAndReturns201() throws Exception {
		UUID id = UUID.randomUUID();
		when(authService.signup(any(SignupRequest.class)))
				.thenReturn(new UserResponse(id, "Salim", "salim@redstack.om", Role.VENDOR, VendorStatus.PENDING));

		mockMvc.perform(post("/api/auth/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"fullName":"Salim","email":"salim@redstack.om","password":"secret123","role":"VENDOR","shopName":"Salim Toys"}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(id.toString()))
				.andExpect(jsonPath("$.role").value("VENDOR"))
				.andExpect(jsonPath("$.vendorStatus").value("PENDING"))
				.andExpect(jsonPath("$.password").doesNotExist())
				.andExpect(jsonPath("$.passwordHash").doesNotExist());
	}

	@Test
	void signupWithInvalidBodyReturns400() throws Exception {
		mockMvc.perform(post("/api/auth/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"fullName":"","email":"not-an-email","password":"short"}
								"""))
				.andExpect(status().isBadRequest());

		verify(authService, never()).signup(any());
	}

	@Test
	void signupWithAdminRoleReturns400() throws Exception {
		when(authService.signup(any(SignupRequest.class)))
				.thenThrow(new AuthService.InvalidSignupException("Only CUSTOMER or VENDOR accounts can sign up"));

		mockMvc.perform(post("/api/auth/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"fullName":"Eve","email":"eve@redstack.om","password":"secret123","role":"ADMIN"}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void duplicateEmailReturns409() throws Exception {
		when(authService.signup(any(SignupRequest.class)))
				.thenThrow(new AuthService.EmailAlreadyUsedException("sara@redstack.om"));

		mockMvc.perform(post("/api/auth/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"fullName":"Sara","email":"sara@redstack.om","password":"secret123"}
								"""))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));
	}

	@Test
	void meWithoutLoginReturns401() throws Exception {
		mockMvc.perform(get("/api/me"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void meWithWrongPasswordReturns401() throws Exception {
		AppUser user = new AppUser("Sara", "sara@redstack.om", passwordEncoder.encode("secret123"), Role.CUSTOMER, AuthProvider.LOCAL, true);
		user.setId(UUID.randomUUID());
		when(userDetailsService.loadUserByUsername("sara@redstack.om")).thenReturn(new AppUserPrincipal(user));

		mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, basic("sara@redstack.om", "wrong-pass")))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void meWithBasicLoginReturnsUserAndRole() throws Exception {
		UUID id = UUID.randomUUID();
		AppUser user = new AppUser("Sara", "sara@redstack.om", passwordEncoder.encode("secret123"), Role.CUSTOMER, AuthProvider.LOCAL, true);
		user.setId(id);
		when(userDetailsService.loadUserByUsername("sara@redstack.om")).thenReturn(new AppUserPrincipal(user));
		when(authService.getCurrentUser(id))
				.thenReturn(new UserResponse(id, "Sara", "sara@redstack.om", Role.CUSTOMER, null));

		mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, basic("sara@redstack.om", "secret123")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(id.toString()))
				.andExpect(jsonPath("$.email").value("sara@redstack.om"))
				.andExpect(jsonPath("$.role").value("CUSTOMER"));
	}
}

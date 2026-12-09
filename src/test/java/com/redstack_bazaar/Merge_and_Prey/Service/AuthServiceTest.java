package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.SignupRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.UserResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.VendorProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

class AuthServiceTest {

	private AppUserRepository appUserRepository;
	private VendorProfileRepository vendorProfileRepository;
	private PasswordEncoder passwordEncoder;
	private AuthService authService;

	// Uses mocked repositories and a real BCrypt encoder
	@BeforeEach
	void setUp() {
		appUserRepository = mock(AppUserRepository.class);
		vendorProfileRepository = mock(VendorProfileRepository.class);
		passwordEncoder = new BCryptPasswordEncoder();
		authService = new AuthService();
		setField(authService, "appUserRepository", appUserRepository);
		setField(authService, "vendorProfileRepository", vendorProfileRepository);
		setField(authService, "passwordEncoder", passwordEncoder);

		when(appUserRepository.saveAndFlush(any(AppUser.class))).thenAnswer(invocation -> {
			AppUser user = invocation.getArgument(0);
			user.setId(UUID.randomUUID());
			return user;
		});
		when(vendorProfileRepository.save(any(VendorProfile.class))).thenAnswer(invocation -> invocation.getArgument(0));
	}

	@Test
	void customerSignupStoresBcryptHashAndNormalizedEmail() {
		SignupRequest request = new SignupRequest("Sara", " Sara@RedStack.OM ", "secret123", null, null);

		UserResponse response = authService.signup(request);

		ArgumentCaptor<AppUser> saved = ArgumentCaptor.forClass(AppUser.class);
		verify(appUserRepository).saveAndFlush(saved.capture());
		AppUser user = saved.getValue();

		assertEquals("sara@redstack.om", user.getEmail());
		assertEquals(Role.CUSTOMER, user.getRole());
		assertEquals(AuthProvider.LOCAL, user.getProvider());
		assertTrue(user.isEnabled());
		assertNotEquals("secret123", user.getPasswordHash());
		assertTrue(passwordEncoder.matches("secret123", user.getPasswordHash()));

		assertEquals(Role.CUSTOMER, response.role());
		assertNull(response.vendorStatus());
		verify(vendorProfileRepository, never()).save(any());
	}

	@Test
	void vendorSignupCreatesPendingProfile() {
		SignupRequest request = new SignupRequest("Salim", "salim@redstack.om", "secret123", Role.VENDOR, "Salim Toys");

		UserResponse response = authService.signup(request);

		ArgumentCaptor<VendorProfile> profile = ArgumentCaptor.forClass(VendorProfile.class);
		verify(vendorProfileRepository).save(profile.capture());
		assertEquals("Salim Toys", profile.getValue().getShopName());
		assertEquals(VendorStatus.PENDING, profile.getValue().getStatus());
		assertEquals(Role.VENDOR, response.role());
		assertEquals(VendorStatus.PENDING, response.vendorStatus());
	}

	@Test
	void vendorWithoutShopNameIsRejected() {
		SignupRequest request = new SignupRequest("Salim", "salim@redstack.om", "secret123", Role.VENDOR, " ");

		assertThrows(AuthService.InvalidSignupException.class, () -> authService.signup(request));
		verify(appUserRepository, never()).saveAndFlush(any());
	}

	@Test
	void adminAndStaffCannotSignUp() {
		SignupRequest admin = new SignupRequest("Eve", "eve@redstack.om", "secret123", Role.ADMIN, null);
		SignupRequest staff = new SignupRequest("Eve", "eve@redstack.om", "secret123", Role.STAFF, null);

		assertThrows(AuthService.InvalidSignupException.class, () -> authService.signup(admin));
		assertThrows(AuthService.InvalidSignupException.class, () -> authService.signup(staff));
		verify(appUserRepository, never()).saveAndFlush(any());
	}

	@Test
	void duplicateEmailIsRejected() {
		when(appUserRepository.existsByEmail("sara@redstack.om")).thenReturn(true);
		SignupRequest request = new SignupRequest("Sara", "SARA@redstack.om", "secret123", null, null);

		assertThrows(AuthService.EmailAlreadyUsedException.class, () -> authService.signup(request));
		verify(appUserRepository, never()).saveAndFlush(any());
	}

	@Test
	void getCurrentUserIncludesVendorStatusForVendors() {
		UUID id = UUID.randomUUID();
		AppUser vendor = new AppUser("Salim", "salim@redstack.om", "hash", Role.VENDOR, AuthProvider.LOCAL, true);
		vendor.setId(id);
		VendorProfile profile = new VendorProfile("Salim Toys", vendor);
		profile.setStatus(VendorStatus.APPROVED);
		when(appUserRepository.findById(id)).thenReturn(Optional.of(vendor));
		when(vendorProfileRepository.findByUser_Id(id)).thenReturn(Optional.of(profile));

		UserResponse response = authService.getCurrentUser(id);

		assertEquals(id, response.id());
		assertEquals("salim@redstack.om", response.email());
		assertEquals(Role.VENDOR, response.role());
		assertEquals(VendorStatus.APPROVED, response.vendorStatus());
	}

	@Test
	void getCurrentUserThrowsWhenUserIsMissing() {
		UUID id = UUID.randomUUID();
		when(appUserRepository.findById(id)).thenReturn(Optional.empty());

		assertThrows(AuthService.UserNotFoundException.class, () -> authService.getCurrentUser(id));
	}
}

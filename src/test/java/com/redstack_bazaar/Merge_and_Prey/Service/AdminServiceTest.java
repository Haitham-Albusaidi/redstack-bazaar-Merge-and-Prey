package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.UserResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.VendorResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.VendorProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

class AdminServiceTest {

	private AppUserRepository appUserRepository;
	private VendorProfileRepository vendorProfileRepository;
	private AdminService adminService;

	private final UUID adminId = UUID.randomUUID();

	// Uses mocked repositories
	@BeforeEach
	void setUp() {
		appUserRepository = mock(AppUserRepository.class);
		vendorProfileRepository = mock(VendorProfileRepository.class);
		adminService = new AdminService();
		setField(adminService, "appUserRepository", appUserRepository);
		setField(adminService, "vendorProfileRepository", vendorProfileRepository);
	}

	private AppUser user(UUID id, Role role) {
		AppUser user = new AppUser("Sara", "sara@redstack.om", "hash", role, AuthProvider.LOCAL, true);
		user.setId(id);
		return user;
	}

	@Test
	void deleteVendorRemovesShopBeforeAccountAndFlushesWithinTheTransaction() {
		UUID userId = UUID.randomUUID();
		AppUser user = user(userId, Role.VENDOR);
		VendorProfile profile = new VendorProfile("Test shop", user);
		when(appUserRepository.findByIdForDeletion(userId)).thenReturn(Optional.of(user));
		when(vendorProfileRepository.findByUser_Id(userId)).thenReturn(Optional.of(profile));

		adminService.deleteAccount(userId);

		var order = inOrder(vendorProfileRepository, appUserRepository);
		order.verify(vendorProfileRepository).delete(profile);
		order.verify(appUserRepository).delete(user);
		order.verify(appUserRepository).flush();
	}

	@Test
	void deleteAccountRejectsAdministratorsAndReportsReferenceConflicts() {
		AppUser admin = user(adminId, Role.ADMIN);
		when(appUserRepository.findByIdForDeletion(adminId)).thenReturn(Optional.of(admin));
		assertThrows(AdminService.InvalidAdminActionException.class, () -> adminService.deleteAccount(adminId));
		verify(appUserRepository, never()).delete(admin);

		UUID userId = UUID.randomUUID();
		when(appUserRepository.findByIdForDeletion(userId)).thenReturn(Optional.of(user(userId, Role.CUSTOMER)));
		doThrow(new DataIntegrityViolationException("Referenced user")).when(appUserRepository).flush();
		assertThrows(AdminService.AccountInUseException.class, () -> adminService.deleteAccount(userId));
	}

	@Test
	void changeRoleUpdatesTheUser() {
		UUID userId = UUID.randomUUID();
		AppUser user = user(userId, Role.CUSTOMER);
		when(appUserRepository.findById(userId)).thenReturn(Optional.of(user));
		when(vendorProfileRepository.findByUser_Id(userId)).thenReturn(Optional.empty());

		UserResponse response = adminService.changeRole(adminId, userId, Role.STAFF);

		assertEquals(Role.STAFF, user.getRole());
		assertEquals(Role.STAFF, response.role());
		assertNull(response.vendorStatus());
	}

	@Test
	void adminCannotChangeOwnRole() {
		assertThrows(AdminService.InvalidAdminActionException.class,
				() -> adminService.changeRole(adminId, adminId, Role.CUSTOMER));
	}

	@Test
	void changeRoleOfMissingUserThrows() {
		UUID userId = UUID.randomUUID();
		when(appUserRepository.findById(userId)).thenReturn(Optional.empty());

		assertThrows(AuthService.UserNotFoundException.class,
				() -> adminService.changeRole(adminId, userId, Role.STAFF));
	}

	@Test
	void changeRoleToVendorWithoutShopIsRejected() {
		UUID userId = UUID.randomUUID();
		AppUser user = user(userId, Role.CUSTOMER);
		when(appUserRepository.findById(userId)).thenReturn(Optional.of(user));
		when(vendorProfileRepository.findByUser_Id(userId)).thenReturn(Optional.empty());

		assertThrows(AdminService.InvalidAdminActionException.class,
				() -> adminService.changeRole(adminId, userId, Role.VENDOR));
		assertEquals(Role.CUSTOMER, user.getRole());
	}

	@Test
	void changeRoleToVendorWithShopKeepsShopStatus() {
		UUID userId = UUID.randomUUID();
		AppUser user = user(userId, Role.CUSTOMER);
		VendorProfile profile = new VendorProfile("Salim Toys", user);
		when(appUserRepository.findById(userId)).thenReturn(Optional.of(user));
		when(vendorProfileRepository.findByUser_Id(userId)).thenReturn(Optional.of(profile));

		UserResponse response = adminService.changeRole(adminId, userId, Role.VENDOR);

		assertEquals(Role.VENDOR, response.role());
		assertEquals(VendorStatus.PENDING, response.vendorStatus());
	}

	@Test
	void approveVendorSetsApproved() {
		UUID vendorId = UUID.randomUUID();
		AppUser owner = user(UUID.randomUUID(), Role.VENDOR);
		VendorProfile profile = new VendorProfile("Salim Toys", owner);
		profile.setId(vendorId);
		when(vendorProfileRepository.findById(vendorId)).thenReturn(Optional.of(profile));

		VendorResponse response = adminService.changeVendorStatus(vendorId, VendorStatus.APPROVED);

		assertEquals(VendorStatus.APPROVED, profile.getStatus());
		assertEquals(VendorStatus.APPROVED, response.status());
		assertEquals(owner.getId(), response.userId());
	}

	@Test
	void blockVendorSetsBlocked() {
		UUID vendorId = UUID.randomUUID();
		VendorProfile profile = new VendorProfile("Salim Toys", user(UUID.randomUUID(), Role.VENDOR));
		profile.setId(vendorId);
		profile.setStatus(VendorStatus.APPROVED);
		when(vendorProfileRepository.findById(vendorId)).thenReturn(Optional.of(profile));

		adminService.changeVendorStatus(vendorId, VendorStatus.BLOCKED);

		assertEquals(VendorStatus.BLOCKED, profile.getStatus());
	}

	@Test
	void changeStatusOfMissingVendorThrows() {
		UUID vendorId = UUID.randomUUID();
		when(vendorProfileRepository.findById(vendorId)).thenReturn(Optional.empty());

		assertThrows(AdminService.VendorNotFoundException.class,
				() -> adminService.changeVendorStatus(vendorId, VendorStatus.APPROVED));
	}
}

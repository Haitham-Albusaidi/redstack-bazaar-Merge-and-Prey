package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.Product;
import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
import com.redstack_bazaar.Merge_and_Prey.repository.VendorProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VendorAccessServiceTest {

	private VendorProfileRepository vendorProfileRepository;
	private VendorAccessService vendorAccessService;

	// Uses a mocked vendor profile repository
	@BeforeEach
	void setUp() {
		vendorProfileRepository = mock(VendorProfileRepository.class);
		vendorAccessService = new VendorAccessService(vendorProfileRepository);
	}

	private VendorProfile shop(UUID userId, VendorStatus status) {
		AppUser owner = new AppUser("Salim", "salim@redstack.om", "hash", Role.VENDOR, AuthProvider.LOCAL, true);
		owner.setId(userId);
		VendorProfile profile = new VendorProfile("Salim Toys", owner);
		profile.setStatus(status);
		return profile;
	}

	@Test
	void approvedVendorPasses() {
		UUID userId = UUID.randomUUID();
		VendorProfile profile = shop(userId, VendorStatus.APPROVED);
		when(vendorProfileRepository.findByUser_Id(userId)).thenReturn(Optional.of(profile));

		assertSame(profile, vendorAccessService.requireApprovedVendor(userId));
	}

	@Test
	void pendingVendorIsDenied() {
		UUID userId = UUID.randomUUID();
		when(vendorProfileRepository.findByUser_Id(userId)).thenReturn(Optional.of(shop(userId, VendorStatus.PENDING)));

		assertThrows(AccessDeniedException.class, () -> vendorAccessService.requireApprovedVendor(userId));
	}

	@Test
	void blockedVendorIsDenied() {
		UUID userId = UUID.randomUUID();
		when(vendorProfileRepository.findByUser_Id(userId)).thenReturn(Optional.of(shop(userId, VendorStatus.BLOCKED)));

		assertThrows(AccessDeniedException.class, () -> vendorAccessService.requireApprovedVendor(userId));
	}

	@Test
	void userWithoutShopIsDenied() {
		UUID userId = UUID.randomUUID();
		when(vendorProfileRepository.findByUser_Id(userId)).thenReturn(Optional.empty());

		assertThrows(AccessDeniedException.class, () -> vendorAccessService.requireApprovedVendor(userId));
	}

	@Test
	void ownerCanEditOwnProductButNotAnotherVendors() {
		UUID ownerId = UUID.randomUUID();
		Product product = new Product("Building blocks", new BigDecimal("4.500"), 10, Category.TOYS, shop(ownerId, VendorStatus.APPROVED));

		assertDoesNotThrow(() -> vendorAccessService.requireOwner(product, ownerId));
		assertThrows(AccessDeniedException.class, () -> vendorAccessService.requireOwner(product, UUID.randomUUID()));
	}
}

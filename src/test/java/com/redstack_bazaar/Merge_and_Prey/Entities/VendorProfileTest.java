package com.redstack_bazaar.Merge_and_Prey.Entities;

import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VendorProfileTest {

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	private AppUser vendorUser() {
		return new AppUser("Salim Toys", "salim@redstack.om", "hash", Role.VENDOR, AuthProvider.LOCAL, true);
	}

	@Test
	void newProfileStartsPending() {
		AppUser user = vendorUser();
		VendorProfile profile = new VendorProfile("Salim Toy Shop", user);

		assertEquals("Salim Toy Shop", profile.getShopName());
		assertSame(user, profile.getUser());
		assertEquals(VendorStatus.PENDING, profile.getStatus());
	}

	@Test
	void onPrePersistSetsPendingWhenStatusIsNull() {
		VendorProfile profile = new VendorProfile("Salim Toy Shop", vendorUser());
		profile.setStatus(null);

		profile.onPrePersist();

		assertEquals(VendorStatus.PENDING, profile.getStatus());
	}

	@Test
	void statusCanBeApprovedOrBlocked() {
		VendorProfile profile = new VendorProfile("Salim Toy Shop", vendorUser());

		profile.setStatus(VendorStatus.APPROVED);
		assertEquals(VendorStatus.APPROVED, profile.getStatus());

		profile.setStatus(VendorStatus.BLOCKED);
		assertEquals(VendorStatus.BLOCKED, profile.getStatus());
	}

	@Test
	void blankShopNameIsRejected() {
		VendorProfile profile = new VendorProfile("  ", vendorUser());

		Set<ConstraintViolation<VendorProfile>> violations = validator.validate(profile);

		assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("shopName")));
	}

	@Test
	void missingUserIsRejected() {
		VendorProfile profile = new VendorProfile("Salim Toy Shop", null);

		Set<ConstraintViolation<VendorProfile>> violations = validator.validate(profile);

		assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("user")));
	}

	@Test
	void equalsComparesByNonNullId() {
		UUID sharedId = UUID.randomUUID();
		VendorProfile first = new VendorProfile();
		first.setId(sharedId);

		VendorProfile second = new VendorProfile();
		second.setId(sharedId);

		VendorProfile transientA = new VendorProfile();
		VendorProfile transientB = new VendorProfile();

		assertEquals(first, second);
		assertEquals(first.hashCode(), second.hashCode());
		assertNotEquals(transientA, transientB);
	}
}

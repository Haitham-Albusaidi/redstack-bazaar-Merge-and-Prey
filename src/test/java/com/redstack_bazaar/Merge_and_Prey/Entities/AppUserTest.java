package com.redstack_bazaar.Merge_and_Prey.Entities;

import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppUserTest {

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	@Test
	void constructorAndAccessorsPopulateAllFields() {
		AppUser user = new AppUser(
				"Sara Al Habsi",
				"sara@redstack.om",
				"$2a$10$hash",
				Role.CUSTOMER,
				AuthProvider.LOCAL,
				true
		);

		UUID id = UUID.randomUUID();
		user.setId(id);

		assertEquals(id, user.getId());
		assertEquals("Sara Al Habsi", user.getFullName());
		assertEquals("sara@redstack.om", user.getEmail());
		assertEquals("$2a$10$hash", user.getPasswordHash());
		assertEquals(Role.CUSTOMER, user.getRole());
		assertEquals(AuthProvider.LOCAL, user.getProvider());
		assertTrue(user.isEnabled());
	}

	@Test
	void emailIsTrimmedAndLowercased() {
		AppUser user = new AppUser("Ali", "  Ali@RedStack.OM ", "hash", Role.VENDOR, AuthProvider.LOCAL, true);
		assertEquals("ali@redstack.om", user.getEmail());

		user.setEmail(" NEW@Mail.com");
		assertEquals("new@mail.com", user.getEmail());
	}

	@Test
	void onPrePersistSetsCreatedAtWhenNull() {
		AppUser user = new AppUser("Ali", "ali@redstack.om", "hash", Role.STAFF, AuthProvider.LOCAL, true);

		user.onPrePersist();

		assertNotNull(user.getCreatedAt());
	}

	@Test
	void equalsComparesByNonNullId() {
		UUID sharedId = UUID.randomUUID();
		AppUser first = new AppUser();
		first.setId(sharedId);

		AppUser second = new AppUser();
		second.setId(sharedId);

		AppUser transientA = new AppUser();
		AppUser transientB = new AppUser();

		assertEquals(first, second);
		assertEquals(first.hashCode(), second.hashCode());
		assertNotEquals(transientA, transientB);
	}

	@Test
	void validUserHasNoViolations() {
		AppUser user = new AppUser("Ali", "ali@redstack.om", "hash", Role.CUSTOMER, AuthProvider.LOCAL, true);
		user.onPrePersist();

		assertTrue(validator.validate(user).isEmpty());
	}

	@Test
	void blankNameIsRejected() {
		AppUser user = new AppUser("  ", "ali@redstack.om", "hash", Role.CUSTOMER, AuthProvider.LOCAL, true);
		user.onPrePersist();

		Set<ConstraintViolation<AppUser>> violations = validator.validate(user);

		assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("fullName")));
	}

	@Test
	void invalidEmailIsRejected() {
		AppUser user = new AppUser("Ali", "not-an-email", "hash", Role.CUSTOMER, AuthProvider.LOCAL, true);
		user.onPrePersist();

		Set<ConstraintViolation<AppUser>> violations = validator.validate(user);

		assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("email")));
	}
}

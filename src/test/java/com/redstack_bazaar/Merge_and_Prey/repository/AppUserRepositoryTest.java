package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class AppUserRepositoryTest {

	@Autowired
	private AppUserRepository appUserRepository;

	@PersistenceContext
	private EntityManager entityManager;

	@Test
	void saveGeneratesIdAndCreatedAtAndFindsByEmail() {
		AppUser user = new AppUser("Sara Al Habsi", "Sara@RedStack.om", "$2a$10$hash", Role.CUSTOMER, AuthProvider.LOCAL, true);

		AppUser saved = appUserRepository.saveAndFlush(user);
		entityManager.clear();

		assertNotNull(saved.getId());
		assertNotNull(saved.getCreatedAt());

		AppUser found = appUserRepository.findByEmail("sara@redstack.om").orElseThrow();
		assertEquals(saved.getId(), found.getId());
		assertEquals(Role.CUSTOMER, found.getRole());
		assertTrue(appUserRepository.existsByEmail("sara@redstack.om"));
	}

	@Test
	void duplicateNormalizedEmailIsRejected() {
		appUserRepository.saveAndFlush(new AppUser("First", "dup@redstack.om", "hash", Role.CUSTOMER, AuthProvider.LOCAL, true));

		AppUser duplicate = new AppUser("Second", " DUP@RedStack.om ", "hash", Role.CUSTOMER, AuthProvider.LOCAL, true);

		assertThrows(DataIntegrityViolationException.class, () -> appUserRepository.saveAndFlush(duplicate));
	}
}

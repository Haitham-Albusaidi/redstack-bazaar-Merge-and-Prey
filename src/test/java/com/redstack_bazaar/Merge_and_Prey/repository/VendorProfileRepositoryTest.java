package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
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

@SpringBootTest
@Transactional
class VendorProfileRepositoryTest {

	@Autowired
	private VendorProfileRepository vendorProfileRepository;

	@Autowired
	private AppUserRepository appUserRepository;

	@PersistenceContext
	private EntityManager entityManager;

	private AppUser saveVendorUser(String email) {
		return appUserRepository.saveAndFlush(new AppUser("Salim", email, "hash", Role.VENDOR, AuthProvider.LOCAL, true));
	}

	@Test
	void profilePersistsWithOwnerAndPendingStatus() {
		AppUser user = saveVendorUser("salim@redstack.om");

		VendorProfile saved = vendorProfileRepository.saveAndFlush(new VendorProfile("Salim Toy Shop", user));
		entityManager.clear();

		assertNotNull(saved.getId());

		VendorProfile found = vendorProfileRepository.findByUser_Id(user.getId()).orElseThrow();
		assertEquals(saved.getId(), found.getId());
		assertEquals("Salim Toy Shop", found.getShopName());
		assertEquals(VendorStatus.PENDING, found.getStatus());
		assertEquals(user.getId(), found.getUser().getId());
	}

	@Test
	void secondProfileForSameUserIsRejected() {
		AppUser user = saveVendorUser("owner@redstack.om");
		vendorProfileRepository.saveAndFlush(new VendorProfile("First Shop", user));

		VendorProfile second = new VendorProfile("Second Shop", user);

		assertThrows(DataIntegrityViolationException.class, () -> vendorProfileRepository.saveAndFlush(second));
	}
}

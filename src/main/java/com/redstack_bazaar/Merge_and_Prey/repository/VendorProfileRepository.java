package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for {@link VendorProfile} entities.
 */
public interface VendorProfileRepository extends JpaRepository<VendorProfile, UUID> {

	// Finds the vendor profile that belongs to a user
	Optional<VendorProfile> findByUser_Id(UUID userId);

	@EntityGraph(attributePaths = "user")
	List<VendorProfile> findAllByOrderByShopNameAscIdAsc();
}

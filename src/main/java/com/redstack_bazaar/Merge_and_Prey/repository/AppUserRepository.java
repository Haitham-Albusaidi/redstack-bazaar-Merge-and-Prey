package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for {@link AppUser} entities.
 */
public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

	// Finds a user by email, pass a normalized email (see AppUser.normalizeEmail)
	Optional<AppUser> findByEmail(String email);

	// Checks if an email is already registered
	boolean existsByEmail(String email);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select account from AppUser account where account.id = :id")
	Optional<AppUser> findByIdForDeletion(@Param("id") UUID id);
}

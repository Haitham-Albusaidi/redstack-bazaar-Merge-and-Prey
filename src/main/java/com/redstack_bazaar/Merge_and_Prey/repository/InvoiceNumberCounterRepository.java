package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.Entities.InvoiceNumberCounter;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

/**
 * Repository for {@link InvoiceNumberCounter} with pessimistic row locking.
 */
public interface InvoiceNumberCounterRepository extends JpaRepository<InvoiceNumberCounter, Integer> {

	// Loads the yearly counter with a database write lock for concurrent checkouts
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<InvoiceNumberCounter> findWithLockByCounterYear(Integer counterYear);
}

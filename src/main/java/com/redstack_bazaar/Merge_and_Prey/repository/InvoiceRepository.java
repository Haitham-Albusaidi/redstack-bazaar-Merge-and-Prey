package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for {@link Invoice} entities.
 */
public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

	// Finds an invoice by its unique invoice number
	Optional<Invoice> findByInvoiceNumber(String invoiceNumber);

	// Finds an invoice by its linked order ID
	Optional<Invoice> findByOrderId(UUID orderId);

	// Fetches the next value from the Oracle invoice_number_seq sequence
	@Query(value = "SELECT invoice_number_seq.NEXTVAL FROM DUAL", nativeQuery = true)
	Long nextInvoiceSequenceValue();
}

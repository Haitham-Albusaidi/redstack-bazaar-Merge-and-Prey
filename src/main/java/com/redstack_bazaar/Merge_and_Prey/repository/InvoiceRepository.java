package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for {@link Invoice} entities.
 */
public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

	// Finds an invoice by its unique invoice number
	Optional<Invoice> findByInvoiceNumber(String invoiceNumber);

	// TODO(#6): Add Optional<Invoice> findByOrderId(UUID orderId); once CustomerOrder is linked.
}

package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import com.redstack_bazaar.Merge_and_Prey.repository.InvoiceNumberCounterRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.InvoiceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class InvoiceBuilderTest {

	// Verifies mixed-category totals, 3-decimal OMR HALF_UP rounding, and VAT base (subtotal + fees)
	@Test
	void buildsMixedCategoryInvoiceMatchingWorkedExample() {
		InvoiceService invoiceService = new InvoiceService(
				mock(InvoiceRepository.class),
				mock(InvoiceNumberCounterRepository.class),
				mock(ApplicationEventPublisher.class),
				Path.of("invoices"),
				Clock.systemUTC()
		);
		UUID orderId = UUID.randomUUID();
		UUID customerId = UUID.randomUUID();
		Instant issuedAt = Instant.parse("2026-12-08T08:00:00Z");

		// VAT base policy: VAT (5%) is calculated on (subtotal + category fees) and rounded HALF_UP to 3 decimals.
		Invoice invoice = invoiceService.calculateInvoice(
				orderId,
				customerId,
				"INV-2026-000123",
				List.of(
						new InvoiceLineItem("Wireless Mouse", "ELECTRONICS", 2, new BigDecimal("12.345")),
						new InvoiceLineItem("Glass Vase", "FRAGILE", 1, new BigDecimal("7.115")),
						new InvoiceLineItem("Olive Oil", "GROCERY", 3, new BigDecimal("3.333"))
				),
				issuedAt
		);

		assertEquals(new BigDecimal("41.804"), invoice.getSubtotal());
		assertEquals(new BigDecimal("0.807"), invoice.getFees());
		assertEquals(new BigDecimal("2.131"), invoice.getVat());
		assertEquals(new BigDecimal("44.742"), invoice.getTotal());
		assertEquals("invoices/INV-2026-000123.txt", invoice.getFilePath());
	}
}

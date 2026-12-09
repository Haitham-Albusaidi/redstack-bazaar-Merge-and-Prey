package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.category.CategoryRuleRegistry;

import com.redstack_bazaar.Merge_and_Prey.repository.CustomerOrderRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.InvoiceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InvoiceNumberGeneratorTest {

	// Verifies sequential INV-YYYY-XXXXXX formatting using the Oracle sequence
	@Test
	void generatesFormattedSequentialNumbers() {
		InvoiceRepository repository = mock(InvoiceRepository.class);
		when(repository.nextInvoiceSequenceValue()).thenReturn(123L, 124L);

		Clock fixedClock = Clock.fixed(Instant.parse("2026-12-08T08:00:00Z"), ZoneOffset.UTC);
		InvoiceService invoiceService = new InvoiceService(
				repository,
				mock(CustomerOrderRepository.class),
				mock(ApplicationEventPublisher.class),
				Path.of("invoices"),
				fixedClock,
				new CategoryRuleRegistry()
		);

		assertEquals("INV-2026-000123", invoiceService.nextInvoiceNumber());
		assertEquals("INV-2026-000124", invoiceService.nextInvoiceNumber());
	}

	// Verifies non-positive sequence numbers are rejected
	@Test
	void rejectsNonPositiveSequence() {
		assertThrows(IllegalArgumentException.class, () -> InvoiceService.formatInvoiceNumber(2026, 0));
	}
}

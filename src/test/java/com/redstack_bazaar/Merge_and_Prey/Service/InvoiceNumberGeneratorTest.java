package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.Entities.InvoiceNumberCounter;
import com.redstack_bazaar.Merge_and_Prey.repository.InvoiceNumberCounterRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InvoiceNumberGeneratorTest {

	// Verifies sequential INV-YYYY-XXXXXX formatting using the persisted counter
	@Test
	void generatesFormattedSequentialNumbers() {
		InvoiceNumberCounterRepository repository = mock(InvoiceNumberCounterRepository.class);
		InvoiceNumberCounter counter = new InvoiceNumberCounter(2026, 122L);
		when(repository.findWithLockByCounterYear(2026)).thenReturn(Optional.of(counter));
		when(repository.saveAndFlush(any(InvoiceNumberCounter.class))).thenAnswer(inv -> inv.getArgument(0));

		Clock fixedClock = Clock.fixed(Instant.parse("2026-12-08T08:00:00Z"), ZoneOffset.UTC);
		InvoiceNumberGenerator generator = new InvoiceNumberGenerator(repository, fixedClock);

		assertEquals("INV-2026-000123", generator.nextInvoiceNumber());
		assertEquals("INV-2026-000124", generator.nextInvoiceNumber());
	}

	// Verifies non-positive sequence numbers are rejected
	@Test
	void rejectsNonPositiveSequence() {
		assertThrows(IllegalArgumentException.class, () -> InvoiceNumberGenerator.formatInvoiceNumber(2026, 0));
	}
}

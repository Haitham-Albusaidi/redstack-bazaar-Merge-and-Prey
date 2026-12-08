package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.Entities.InvoiceNumberCounter;
import com.redstack_bazaar.Merge_and_Prey.repository.InvoiceNumberCounterRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Year;

/**
 * Generates unique, sequential invoice numbers in INV-YYYY-000001 format.
 */
@Service
public class InvoiceNumberGenerator {

	private final InvoiceNumberCounterRepository counterRepository;
	private final Clock clock;

	// Creates the generator with the system UTC clock
	public InvoiceNumberGenerator(InvoiceNumberCounterRepository counterRepository) {
		this(counterRepository, Clock.systemUTC());
	}

	// Creates the generator with an injectable clock for deterministic testing
	InvoiceNumberGenerator(InvoiceNumberCounterRepository counterRepository, Clock clock) {
		this.counterRepository = counterRepository;
		this.clock = clock;
	}

	// Allocates the next thread-safe invoice number for the current year
	@Transactional
	public String nextInvoiceNumber() {
		int year = Year.now(clock).getValue();
		long sequence = nextSequenceValue(year);
		return formatInvoiceNumber(year, sequence);
	}

	// Formats a year and sequence number as INV-YYYY-XXXXXX
	public static String formatInvoiceNumber(int year, long sequence) {
		if (sequence <= 0) {
			throw new IllegalArgumentException("sequence must be positive");
		}
		return String.format("INV-%04d-%06d", year, sequence);
	}

	// Increments the locked yearly counter, creating the row if missing
	private long nextSequenceValue(int year) {
		InvoiceNumberCounter counter = counterRepository.findWithLockByCounterYear(year)
				.orElseGet(() -> initializeYearCounter(year));
		long next = counter.nextValue();
		counterRepository.saveAndFlush(counter);
		return next;
	}

	// Safely initializes a counter row if another transaction inserted it first
	private InvoiceNumberCounter initializeYearCounter(int year) {
		try {
			return counterRepository.saveAndFlush(new InvoiceNumberCounter(year, 0L));
		} catch (DataIntegrityViolationException ex) {
			return counterRepository.findWithLockByCounterYear(year)
					.orElseThrow(() -> ex);
		}
	}
}

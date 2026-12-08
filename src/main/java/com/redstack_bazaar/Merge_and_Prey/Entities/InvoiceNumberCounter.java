package com.redstack_bazaar.Merge_and_Prey.Entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Persisted per-year sequence counter for generating thread-safe invoice numbers.
 */
@Entity
@Table(name = "invoice_counters")
public class InvoiceNumberCounter {

	@Id
	@Column(name = "counter_year", nullable = false)
	private Integer counterYear;

	@Column(name = "last_value", nullable = false)
	private Long lastValue;

	// Default JPA constructor
	protected InvoiceNumberCounter() {
	}

	// Creates a counter initialized for the given year
	public InvoiceNumberCounter(Integer counterYear, Long lastValue) {
		this.counterYear = counterYear;
		this.lastValue = lastValue;
	}

	// Returns the counter year
	public Integer getCounterYear() {
		return counterYear;
	}

	// Returns the last issued sequence value
	public Long getLastValue() {
		return lastValue;
	}

	// Advances and returns the next sequence value
	public long nextValue() {
		this.lastValue = (this.lastValue == null ? 0L : this.lastValue) + 1L;
		return this.lastValue;
	}
}

package com.redstack_bazaar.Merge_and_Prey.DTO;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Request DTO for generating an invoice for a persisted order and its stored line items.
 */
public record GenerateInvoiceRequest(
		UUID orderId,
		List<InvoiceLineItem> lines
) {

	// Validates request fields and makes a defensive copy of line items
	public GenerateInvoiceRequest {
		Objects.requireNonNull(orderId, "orderId must not be null");
		Objects.requireNonNull(lines, "lines must not be null");
		if (lines.isEmpty()) {
			throw new IllegalArgumentException("lines must not be empty");
		}
		lines = List.copyOf(lines);
	}
}

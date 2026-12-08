package com.redstack_bazaar.Merge_and_Prey.DTO;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Request DTO containing order identifiers and line items needed to generate an invoice.
 */
public record GenerateInvoiceRequest(
		@NotNull UUID orderId,
		@NotNull UUID customerId,
		@NotEmpty List<@Valid InvoiceLineItem> lines
) {

	// Normalizes the line item list to an immutable copy
	public GenerateInvoiceRequest {
		lines = lines == null ? List.of() : List.copyOf(lines);
	}
}

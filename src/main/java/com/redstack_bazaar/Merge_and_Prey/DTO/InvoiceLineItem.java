package com.redstack_bazaar.Merge_and_Prey.DTO;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Represents a stored order line item used to calculate and render an invoice.
 */
public record InvoiceLineItem(
		String itemName,
		String category,
		int quantity,
		BigDecimal unitPrice
) {

	// Validates line item fields upon construction
	public InvoiceLineItem {
		if (itemName == null || itemName.isBlank()) {
			throw new IllegalArgumentException("itemName must not be blank");
		}
		if (category == null || category.isBlank()) {
			throw new IllegalArgumentException("category must not be blank");
		}
		if (quantity <= 0) {
			throw new IllegalArgumentException("quantity must be positive");
		}
		Objects.requireNonNull(unitPrice, "unitPrice must not be null");
		if (unitPrice.signum() < 0) {
			throw new IllegalArgumentException("unitPrice must not be negative");
		}
	}

	// Computes the unrounded line total from quantity and unit price
	public BigDecimal lineTotal() {
		return unitPrice.multiply(BigDecimal.valueOf(quantity));
	}
}

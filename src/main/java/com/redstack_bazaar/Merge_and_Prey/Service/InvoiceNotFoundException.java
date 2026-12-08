package com.redstack_bazaar.Merge_and_Prey.Service;

import java.util.UUID;

/**
 * Thrown when an invoice cannot be found for the requested ID.
 */
public class InvoiceNotFoundException extends RuntimeException {

	// Creates an exception for a missing invoice ID
	public InvoiceNotFoundException(UUID invoiceId) {
		super("Invoice not found: " + invoiceId);
	}
}

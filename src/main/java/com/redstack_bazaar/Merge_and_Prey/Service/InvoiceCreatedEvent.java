package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;

import java.util.List;

/**
 * Domain event published when an invoice is persisted and ready for post-commit file output.
 */
public record InvoiceCreatedEvent(
		Invoice invoice,
		List<InvoiceLineItem> lines
) {
}

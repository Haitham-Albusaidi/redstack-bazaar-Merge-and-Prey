package com.redstack_bazaar.Merge_and_Prey.DTO;

import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Response DTO exposing persisted invoice metadata and 3-decimal OMR totals.
 */
public record InvoiceResponse(
		UUID id,
		UUID orderId,
		UUID customerId,
		String invoiceNumber,
		BigDecimal subtotal,
		BigDecimal fees,
		BigDecimal vat,
		BigDecimal total,
		String filePath,
		Instant issuedAt
) {

	// Maps an Invoice entity into an InvoiceResponse DTO
	public static InvoiceResponse from(Invoice invoice) {
		Objects.requireNonNull(invoice, "invoice must not be null");
		return new InvoiceResponse(
				invoice.getId(),
				invoice.getOrderId(),
				invoice.getCustomerId(),
				invoice.getInvoiceNumber(),
				invoice.getSubtotal(),
				invoice.getFees(),
				invoice.getVat(),
				invoice.getTotal(),
				invoice.getFilePath(),
				invoice.getIssuedAt()
		);
	}
}

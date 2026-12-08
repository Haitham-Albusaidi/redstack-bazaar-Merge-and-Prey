package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.CustomerOrder;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InvoiceBuilderTest {

	// Verifies mixed-category totals, 3-decimal OMR HALF_UP rounding, and VAT base (subtotal + fees)
	@Test
	void buildsMixedCategoryInvoiceMatchingWorkedExample() {
		AppUser customer = new AppUser(
				"Test Customer",
				"customer@example.com",
				"hash",
				Role.CUSTOMER,
				AuthProvider.LOCAL,
				true
		);
		CustomerOrder order = new CustomerOrder(customer);
		LocalDateTime issuedAt = LocalDateTime.of(2026, 12, 8, 8, 0);

		// VAT base policy: VAT (5%) is calculated on (subtotal + category fees) and rounded HALF_UP to 3 decimals.
		Invoice invoice = InvoiceService.builder()
				.order(order)
				.invoiceNumber("INV-2026-000123")
				.issuedAt(issuedAt)
				.addLine(new InvoiceLineItem("Wireless Mouse", "ELECTRONICS", 2, new BigDecimal("12.345")))
				.addLine(new InvoiceLineItem("Glass Vase", "FRAGILE", 1, new BigDecimal("7.115")))
				.addLine(new InvoiceLineItem("Olive Oil", "GROCERY", 3, new BigDecimal("3.333")))
				.build();

		assertEquals(new BigDecimal("41.804"), invoice.getSubtotal());
		assertEquals(new BigDecimal("0.807"), invoice.getFees());
		assertEquals(new BigDecimal("2.131"), invoice.getVat());
		assertEquals(new BigDecimal("44.742"), invoice.getTotal());
		assertEquals("invoices/INV-2026-000123.txt", invoice.getFilePath());
	}

	// Verifies furniture adds 5.000 OMR per line and electronics adds 2% of line total
	@Test
	void buildsMixedFurnitureAndElectronicsInvoice() {
		AppUser customer = new AppUser(
				"Test Customer",
				"customer@example.com",
				"hash",
				Role.CUSTOMER,
				AuthProvider.LOCAL,
				true
		);
		CustomerOrder order = new CustomerOrder(customer);
		LocalDateTime issuedAt = LocalDateTime.of(2026, 12, 8, 8, 0);

		Invoice invoice = InvoiceService.builder()
				.order(order)
				.invoiceNumber("INV-2026-000124")
				.issuedAt(issuedAt)
				.addLine(new InvoiceLineItem("Oak Desk", "FURNITURE", 2, new BigDecimal("45.000")))
				.addLine(new InvoiceLineItem("Wireless Mouse", "ELECTRONICS", 2, new BigDecimal("12.345")))
				.build();

		assertEquals(new BigDecimal("114.690"), invoice.getSubtotal());
		assertEquals(new BigDecimal("5.494"), invoice.getFees());
		assertEquals(new BigDecimal("6.009"), invoice.getVat());
		assertEquals(new BigDecimal("126.193"), invoice.getTotal());
	}
}

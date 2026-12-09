package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.CustomerOrder;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import com.redstack_bazaar.Merge_and_Prey.category.CategoryRuleRegistry;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InvoiceBuilderTest {

	private final CategoryRuleRegistry categoryRuleRegistry = new CategoryRuleRegistry();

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
		Invoice invoice = InvoiceService.builder(categoryRuleRegistry)
				.order(order)
				.invoiceNumber("INV-2026-000123")
				.issuedAt(issuedAt)
				.addLine(new InvoiceLineItem("Wireless Mouse", Category.ELECTRONICS, 2, new BigDecimal("12.345")))
				.addLine(new InvoiceLineItem("Cotton Shirt", Category.CLOTHES, 1, new BigDecimal("7.115")))
				.addLine(new InvoiceLineItem("Wooden Blocks", Category.TOYS, 3, new BigDecimal("3.333")))
				.build();

		assertEquals(new BigDecimal("41.804"), invoice.getSubtotal());
		assertEquals(new BigDecimal("0.494"), invoice.getFees());
		assertEquals(new BigDecimal("2.115"), invoice.getVat());
		assertEquals(new BigDecimal("44.413"), invoice.getTotal());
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

		Invoice invoice = InvoiceService.builder(categoryRuleRegistry)
				.order(order)
				.invoiceNumber("INV-2026-000124")
				.issuedAt(issuedAt)
				.addLine(new InvoiceLineItem("Oak Desk", Category.FURNITURE, 2, new BigDecimal("45.000")))
				.addLine(new InvoiceLineItem("Wireless Mouse", Category.ELECTRONICS, 2, new BigDecimal("12.345")))
				.build();

		assertEquals(new BigDecimal("114.690"), invoice.getSubtotal());
		assertEquals(new BigDecimal("5.494"), invoice.getFees());
		assertEquals(new BigDecimal("6.009"), invoice.getVat());
		assertEquals(new BigDecimal("126.193"), invoice.getTotal());
	}

	// Verifies 2 furniture units at 20 OMR add 5 OMR/line, 100 OMR electronics adds 2 OMR, and clothes/toys add 0
	@Test
	void verifiesCategoryRuleRegistryFeesForAllFourCategories() {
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

		Invoice invoice = InvoiceService.builder(categoryRuleRegistry)
				.order(order)
				.invoiceNumber("INV-2026-000125")
				.issuedAt(issuedAt)
				.addLine(new InvoiceLineItem("Dining Chair", Category.FURNITURE, 2, new BigDecimal("20.000")))
				.addLine(new InvoiceLineItem("Monitor", Category.ELECTRONICS, 1, new BigDecimal("100.000")))
				.addLine(new InvoiceLineItem("Jacket", Category.CLOTHES, 1, new BigDecimal("15.000")))
				.addLine(new InvoiceLineItem("Puzzle", Category.TOYS, 1, new BigDecimal("10.000")))
				.build();

		assertEquals(new BigDecimal("165.000"), invoice.getSubtotal());
		assertEquals(new BigDecimal("7.000"), invoice.getFees());
		assertEquals(new BigDecimal("8.600"), invoice.getVat());
		assertEquals(new BigDecimal("180.600"), invoice.getTotal());
	}
}

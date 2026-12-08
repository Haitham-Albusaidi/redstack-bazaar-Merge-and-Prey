package com.redstack_bazaar.Merge_and_Prey.Entities;

import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class InvoiceTest {

	@Test
	void constructorAndAccessorsPopulateAllFields() {
		AppUser customer = new AppUser(
				"Test Customer",
				"customer@example.com",
				"hash",
				Role.CUSTOMER,
				AuthProvider.LOCAL,
				true
		);
		CustomerOrder order = new CustomerOrder(customer);
		LocalDateTime issuedAt = LocalDateTime.of(2026, 12, 7, 15, 0);
		Invoice invoice = new Invoice(
				order,
				"INV-2026-0001",
				new BigDecimal("100.125"),
				new BigDecimal("5.005"),
				new BigDecimal("5.257"),
				new BigDecimal("110.387"),
				"invoices/INV-2026-0001.txt",
				issuedAt
		);

		UUID id = UUID.randomUUID();
		invoice.setId(id);

		assertEquals(id, invoice.getId());
		assertEquals(order, invoice.getOrder());
		assertEquals("INV-2026-0001", invoice.getInvoiceNumber());
		assertEquals(new BigDecimal("100.125"), invoice.getSubtotal());
		assertEquals(new BigDecimal("5.005"), invoice.getFees());
		assertEquals(new BigDecimal("5.257"), invoice.getVat());
		assertEquals(new BigDecimal("110.387"), invoice.getTotal());
		assertEquals("invoices/INV-2026-0001.txt", invoice.getFilePath());
		assertEquals(issuedAt, invoice.getIssuedAt());
	}

	@Test
	void onPrePersistSetsIssuedAtWhenNull() {
		Invoice invoice = new Invoice(
				null,
				"INV-2026-0002",
				new BigDecimal("50.000"),
				new BigDecimal("2.000"),
				new BigDecimal("2.600"),
				new BigDecimal("54.600"),
				"invoices/INV-2026-0002.txt",
				null
		);

		invoice.onPrePersist();

		assertNotNull(invoice.getIssuedAt());
	}

	@Test
	void equalsComparesByNonNullId() {
		UUID sharedId = UUID.randomUUID();
		Invoice first = new Invoice();
		first.setId(sharedId);

		Invoice second = new Invoice();
		second.setId(sharedId);

		Invoice transientA = new Invoice();
		Invoice transientB = new Invoice();

		assertEquals(first, second);
		assertEquals(first.hashCode(), second.hashCode());
		assertNotEquals(transientA, transientB);
	}
}

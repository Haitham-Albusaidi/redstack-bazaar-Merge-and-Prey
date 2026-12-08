package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.category.CategoryRuleRegistry;

import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.CustomerOrder;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.repository.InvoiceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.ApplicationEventPublisher;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class InvoiceFileServiceTest {

	@TempDir
	Path tempDir;

	// Verifies file creation, content fields, and safe idempotent retry from committed data
	@Test
	void writesAndRetriesInvoiceTextFileIdempotently() throws IOException {
		InvoiceService invoiceService = new InvoiceService(
				mock(InvoiceRepository.class),
				mock(ApplicationEventPublisher.class),
				tempDir,
				Clock.systemUTC(),
				new CategoryRuleRegistry()
		);
		AppUser customer = new AppUser(
				"Test Customer",
				"customer@example.com",
				"hash",
				Role.CUSTOMER,
				AuthProvider.LOCAL,
				true
		);
		CustomerOrder order = new CustomerOrder(customer);
		List<InvoiceLineItem> lines = List.of(
				new InvoiceLineItem("Wireless Mouse", "ELECTRONICS", 2, new BigDecimal("12.345"))
		);
		Invoice invoice = InvoiceService.builder()
				.order(order)
				.invoiceNumber("INV-2026-000123")
				.issuedAt(LocalDateTime.of(2026, 12, 8, 8, 0))
				.addLines(lines)
				.build();

		Path firstWrite = invoiceService.writeInvoiceFile(invoice, lines);
		String firstContent = Files.readString(firstWrite);

		Path retryWrite = invoiceService.writeInvoiceFile(invoice, lines);
		String retryContent = Files.readString(retryWrite);

		assertEquals(firstWrite, retryWrite);
		assertEquals(firstContent, retryContent);
		assertTrue(firstContent.contains("INV-2026-000123"));
		assertTrue(firstContent.contains("Wireless Mouse [ELECTRONICS] x 2 @ 12.345 OMR = 24.690 OMR"));
		assertTrue(firstContent.contains("Subtotal: 24.690 OMR"));
		assertTrue(firstContent.contains("Fees: 0.494 OMR"));
		assertTrue(firstContent.contains("VAT (5%): 1.259 OMR"));
		assertTrue(firstContent.contains("Total: 26.443 OMR"));
	}

	// Verifies path traversal outside the invoices directory is blocked
	@Test
	void rejectsPathTraversal() {
		InvoiceService invoiceService = new InvoiceService(
				mock(InvoiceRepository.class),
				mock(ApplicationEventPublisher.class),
				tempDir,
				Clock.systemUTC(),
				new CategoryRuleRegistry()
		);
		assertThrows(SecurityException.class, () -> invoiceService.resolveSafePath("../secret.txt"));
	}

	// Verifies mixed furniture/electronics text file totals match the persisted invoice totals
	@Test
	void mixedFurnitureAndElectronicsFileMatchesStoredTotals() throws IOException {
		InvoiceService invoiceService = new InvoiceService(
				mock(InvoiceRepository.class),
				mock(ApplicationEventPublisher.class),
				tempDir,
				Clock.systemUTC(),
				new CategoryRuleRegistry()
		);
		AppUser customer = new AppUser(
				"Test Customer",
				"customer@example.com",
				"hash",
				Role.CUSTOMER,
				AuthProvider.LOCAL,
				true
		);
		CustomerOrder order = new CustomerOrder(customer);
		List<InvoiceLineItem> lines = List.of(
				new InvoiceLineItem("Oak Desk", "FURNITURE", 2, new BigDecimal("45.000")),
				new InvoiceLineItem("Wireless Mouse", "ELECTRONICS", 2, new BigDecimal("12.345"))
		);
		Invoice invoice = InvoiceService.builder()
				.order(order)
				.invoiceNumber("INV-2026-000124")
				.issuedAt(LocalDateTime.of(2026, 12, 8, 8, 0))
				.addLines(lines)
				.build();

		Path written = invoiceService.writeInvoiceFile(invoice, lines);
		String content = Files.readString(written);

		assertTrue(content.contains("Subtotal: " + invoice.getSubtotal().toPlainString() + " OMR"));
		assertTrue(content.contains("Fees: " + invoice.getFees().toPlainString() + " OMR"));
		assertTrue(content.contains("VAT (5%): " + invoice.getVat().toPlainString() + " OMR"));
		assertTrue(content.contains("Total: " + invoice.getTotal().toPlainString() + " OMR"));
	}
}

package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import com.redstack_bazaar.Merge_and_Prey.repository.InvoiceNumberCounterRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.InvoiceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.ApplicationEventPublisher;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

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
				mock(InvoiceNumberCounterRepository.class),
				mock(ApplicationEventPublisher.class),
				tempDir,
				Clock.systemUTC()
		);
		List<InvoiceLineItem> lines = List.of(
				new InvoiceLineItem("Wireless Mouse", "ELECTRONICS", 2, new BigDecimal("12.345"))
		);
		Invoice invoice = InvoiceService.builder()
				.orderId(UUID.randomUUID())
				.customerId(UUID.randomUUID())
				.invoiceNumber("INV-2026-000123")
				.issuedAt(Instant.parse("2026-12-08T08:00:00Z"))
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
				mock(InvoiceNumberCounterRepository.class),
				mock(ApplicationEventPublisher.class),
				tempDir,
				Clock.systemUTC()
		);
		assertThrows(SecurityException.class, () -> invoiceService.resolveSafePath("../secret.txt"));
	}
}

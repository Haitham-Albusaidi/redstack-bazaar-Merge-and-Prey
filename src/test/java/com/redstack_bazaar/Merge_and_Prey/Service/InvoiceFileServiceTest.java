package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.category.CategoryRuleRegistry;

import com.redstack_bazaar.Merge_and_Prey.DTO.GenerateInvoiceRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.CustomerOrder;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.repository.CustomerOrderRepository;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InvoiceFileServiceTest {

	@TempDir
	Path tempDir;

	// Verifies file creation, content fields, and safe idempotent retry from committed data
	@Test
	void writesAndRetriesInvoiceTextFileIdempotently() throws IOException {
		InvoiceService invoiceService = new InvoiceService(
				mock(InvoiceRepository.class),
				mock(CustomerOrderRepository.class),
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
				new InvoiceLineItem("Wireless Mouse", Category.ELECTRONICS, 2, new BigDecimal("12.345"))
		);
		Invoice invoice = InvoiceService.builder(new CategoryRuleRegistry())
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
				mock(CustomerOrderRepository.class),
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
				mock(CustomerOrderRepository.class),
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
				new InvoiceLineItem("Oak Desk", Category.FURNITURE, 2, new BigDecimal("45.000")),
				new InvoiceLineItem("Wireless Mouse", Category.ELECTRONICS, 2, new BigDecimal("12.345"))
		);
		Invoice invoice = InvoiceService.builder(new CategoryRuleRegistry())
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

	// Verifies generateInvoiceForOrder uses CategoryRuleRegistry for mixed furniture/electronics orders
	@Test
	void generateInvoiceForOrderUsesCategoryRuleRegistryForMixedFurnitureAndElectronics() throws IOException {
		InvoiceRepository invoiceRepository = mock(InvoiceRepository.class);
		CustomerOrderRepository customerOrderRepository = mock(CustomerOrderRepository.class);
		when(invoiceRepository.findByOrderId(any())).thenReturn(java.util.Optional.empty());
		when(invoiceRepository.nextInvoiceSequenceValue()).thenReturn(124L);
		when(invoiceRepository.saveAndFlush(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

		InvoiceService invoiceService = new InvoiceService(
				invoiceRepository,
				customerOrderRepository,
				mock(ApplicationEventPublisher.class),
				tempDir,
				Clock.systemUTC(),
				new CategoryRuleRegistry()
		);
		java.util.UUID orderId = java.util.UUID.randomUUID();
		CustomerOrder order = mock(CustomerOrder.class);
		when(order.getId()).thenReturn(orderId);
		when(customerOrderRepository.findById(orderId)).thenReturn(java.util.Optional.of(order));

		List<InvoiceLineItem> lines = List.of(
				new InvoiceLineItem("Oak Desk", Category.FURNITURE, 2, new BigDecimal("45.000")),
				new InvoiceLineItem("Wireless Mouse", Category.ELECTRONICS, 2, new BigDecimal("12.345"))
		);

		InvoiceResponse saved = invoiceService.generateInvoiceForOrder(new GenerateInvoiceRequest(orderId, lines));
		Path written = invoiceService.writeInvoiceFile(saved, lines);
		String content = Files.readString(written);

		assertEquals(new BigDecimal("114.690"), saved.subtotal());
		assertEquals(new BigDecimal("5.494"), saved.fees());
		assertEquals(new BigDecimal("6.009"), saved.vat());
		assertEquals(new BigDecimal("126.193"), saved.total());
		assertTrue(content.contains("Subtotal: 114.690 OMR"));
		assertTrue(content.contains("Fees: 5.494 OMR"));
		assertTrue(content.contains("VAT (5%): 6.009 OMR"));
		assertTrue(content.contains("Total: 126.193 OMR"));
	}
}

package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import com.redstack_bazaar.Merge_and_Prey.Service.CategoryFeeCalculator;
import com.redstack_bazaar.Merge_and_Prey.Service.DefaultCategoryFeeCalculator;
import com.redstack_bazaar.Merge_and_Prey.Service.InvoiceBuilder;
import com.redstack_bazaar.Merge_and_Prey.Service.InvoiceFileService;
import com.redstack_bazaar.Merge_and_Prey.Service.InvoiceNumberGenerator;
import com.redstack_bazaar.Merge_and_Prey.Service.InvoiceService;
import com.redstack_bazaar.Merge_and_Prey.repository.InvoiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InvoiceControllerTest {

	@TempDir
	Path tempDir;

	private InvoiceRepository invoiceRepository;
	private InvoiceFileService invoiceFileService;
	private MockMvc mockMvc;

	private UUID ownerId;
	private UUID invoiceId;
	private Invoice invoice;

	// Sets up MockMvc, a persisted invoice fixture, and its generated text file
	@BeforeEach
	void setUp() {
		invoiceRepository = mock(InvoiceRepository.class);
		invoiceFileService = spy(new InvoiceFileService(tempDir));
		CategoryFeeCalculator feeCalculator = new DefaultCategoryFeeCalculator();
		InvoiceService invoiceService = new InvoiceService(
				invoiceRepository,
				mock(InvoiceNumberGenerator.class),
				feeCalculator,
				mock(ApplicationEventPublisher.class)
		);
		mockMvc = MockMvcBuilders.standaloneSetup(new InvoiceController(invoiceService, invoiceFileService)).build();

		ownerId = UUID.randomUUID();
		invoiceId = UUID.randomUUID();
		List<InvoiceLineItem> lines = List.of(
				new InvoiceLineItem("Wireless Mouse", "ELECTRONICS", 2, new BigDecimal("12.345")),
				new InvoiceLineItem("Glass Vase", "FRAGILE", 1, new BigDecimal("7.115"))
		);

		invoice = InvoiceBuilder.create()
				.orderId(UUID.randomUUID())
				.customerId(ownerId)
				.invoiceNumber("INV-2026-000123")
				.issuedAt(Instant.parse("2026-12-08T08:00:00Z"))
				.feeCalculator(feeCalculator)
				.addLines(lines)
				.build();
		invoice.setId(invoiceId);

		invoiceFileService.writeInvoiceFile(invoice, lines);
		clearInvocations(invoiceFileService);
		when(invoiceRepository.findById(invoiceId)).thenReturn(Optional.of(invoice));
	}

	// Verifies the owning customer can download their invoice as text/plain
	@Test
	void ownerCanDownloadOwnInvoice() throws Exception {
		TestingAuthenticationToken ownerAuth = new TestingAuthenticationToken(ownerId.toString(), null, "ROLE_CUSTOMER");

		mockMvc.perform(get("/api/invoices/{id}/download", invoiceId).principal(ownerAuth))
				.andExpect(status().isOk())
				.andExpect(content().contentType("text/plain;charset=UTF-8"))
				.andExpect(header().string("Content-Disposition", containsString("INV-2026-000123.txt")))
				.andExpect(content().string(containsString("Total: 34.138 OMR")));
	}

	// Verifies an admin can download any customer's invoice
	@Test
	void adminCanDownloadAnyInvoice() throws Exception {
		TestingAuthenticationToken adminAuth = new TestingAuthenticationToken(UUID.randomUUID().toString(), null, "ROLE_ADMIN");

		mockMvc.perform(get("/api/invoices/{id}/download", invoiceId).principal(adminAuth))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("INV-2026-000123")));
	}

	// Verifies another customer is forbidden and file resolution is not attempted
	@Test
	void otherCustomerCannotDownloadInvoice() throws Exception {
		TestingAuthenticationToken otherAuth = new TestingAuthenticationToken(UUID.randomUUID().toString(), null, "ROLE_CUSTOMER");

		mockMvc.perform(get("/api/invoices/{id}/download", invoiceId).principal(otherAuth))
				.andExpect(status().isForbidden());

		verify(invoiceFileService, never()).resolveSafePath(invoice.getFilePath());
	}

	// Verifies a missing invoice returns 404 Not Found
	@Test
	void missingInvoiceReturnsNotFound() throws Exception {
		UUID missingId = UUID.randomUUID();
		when(invoiceRepository.findById(missingId)).thenReturn(Optional.empty());
		TestingAuthenticationToken ownerAuth = new TestingAuthenticationToken(ownerId.toString(), null, "ROLE_CUSTOMER");

		mockMvc.perform(get("/api/invoices/{id}/download", missingId).principal(ownerAuth))
				.andExpect(status().isNotFound());
	}
}

package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.CustomerOrder;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import com.redstack_bazaar.Merge_and_Prey.Service.InvoiceService;
import com.redstack_bazaar.Merge_and_Prey.category.CategoryRuleRegistry;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import com.redstack_bazaar.Merge_and_Prey.exception.GlobalExceptionHandler;
import com.redstack_bazaar.Merge_and_Prey.repository.CustomerOrderRepository;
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
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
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
import static org.springframework.test.util.ReflectionTestUtils.setField;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InvoiceControllerTest {

	@TempDir
	Path tempDir;

	private InvoiceRepository invoiceRepository;
	private InvoiceService invoiceService;
	private MockMvc mockMvc;

	private UUID ownerId;
	private UUID invoiceId;
	private Invoice invoice;

	// Sets up MockMvc, a persisted invoice fixture, and its generated text file
	@BeforeEach
	void setUp() {
		invoiceRepository = mock(InvoiceRepository.class);
		Clock fixedClock = Clock.fixed(Instant.parse("2026-12-08T08:00:00Z"), ZoneOffset.UTC);
		invoiceService = spy(new InvoiceService());
		setField(invoiceService, "invoiceRepository", invoiceRepository);
		setField(invoiceService, "eventPublisher", mock(ApplicationEventPublisher.class));
		setField(invoiceService, "invoicesRoot", tempDir.toAbsolutePath().normalize());
		setField(invoiceService, "clock", fixedClock);
		setField(invoiceService, "categoryRuleRegistry", new CategoryRuleRegistry());

		InvoiceController invoiceController = new InvoiceController();
		setField(invoiceController, "invoiceService", invoiceService);
    setField(invoiceService, "customerOrderRepository", mock(CustomerOrderRepository.class));
		mockMvc = MockMvcBuilders.standaloneSetup(invoiceController)
				.setControllerAdvice(new GlobalExceptionHandler())
				.build();

		ownerId = UUID.randomUUID();
		invoiceId = UUID.randomUUID();
		AppUser owner = mock(AppUser.class);
		when(owner.getId()).thenReturn(ownerId);
		CustomerOrder order = mock(CustomerOrder.class);
		when(order.getId()).thenReturn(UUID.randomUUID());
		when(order.getCustomer()).thenReturn(owner);

		List<InvoiceLineItem> lines = List.of(
				new InvoiceLineItem("Wireless Mouse", Category.ELECTRONICS, 2, new BigDecimal("12.345")),
				new InvoiceLineItem("Cotton Shirt", Category.CLOTHES, 1, new BigDecimal("7.115"))
		);

		invoice = InvoiceService.builder(new CategoryRuleRegistry())
				.order(order)
				.invoiceNumber("INV-2026-000123")
				.issuedAt(LocalDateTime.of(2026, 12, 8, 8, 0))
				.addLines(lines)
				.build();
		invoice.setId(invoiceId);

		invoiceService.writeInvoiceFile(invoice, lines);
		clearInvocations(invoiceService);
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
				.andExpect(content().string(containsString("Total: 33.914 OMR")));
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
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.status").value(403))
				.andExpect(jsonPath("$.path").value("/api/invoices/" + invoiceId + "/download"));

		verify(invoiceService, never()).resolveSafePath(invoice.getFilePath());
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

	// Verifies downloaded text for a mixed furniture/electronics order matches stored invoice totals
	@Test
	void downloadedMixedFurnitureAndElectronicsInvoiceMatchesStoredTotals() throws Exception {
		UUID mixedInvoiceId = UUID.randomUUID();
		AppUser owner = mock(AppUser.class);
		when(owner.getId()).thenReturn(ownerId);
		CustomerOrder order = mock(CustomerOrder.class);
		when(order.getId()).thenReturn(UUID.randomUUID());
		when(order.getCustomer()).thenReturn(owner);

		List<InvoiceLineItem> mixedLines = List.of(
				new InvoiceLineItem("Oak Desk", Category.FURNITURE, 2, new BigDecimal("45.000")),
				new InvoiceLineItem("Wireless Mouse", Category.ELECTRONICS, 2, new BigDecimal("12.345"))
		);
		Invoice mixedInvoice = InvoiceService.builder(new CategoryRuleRegistry())
				.order(order)
				.invoiceNumber("INV-2026-000124")
				.issuedAt(LocalDateTime.of(2026, 12, 8, 8, 0))
				.addLines(mixedLines)
				.build();
		mixedInvoice.setId(mixedInvoiceId);
		invoiceService.writeInvoiceFile(mixedInvoice, mixedLines);
		when(invoiceRepository.findById(mixedInvoiceId)).thenReturn(Optional.of(mixedInvoice));

		TestingAuthenticationToken ownerAuth = new TestingAuthenticationToken(ownerId.toString(), null, "ROLE_CUSTOMER");
		mockMvc.perform(get("/api/invoices/{id}/download", mixedInvoiceId).principal(ownerAuth))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Subtotal: " + mixedInvoice.getSubtotal().toPlainString() + " OMR")))
				.andExpect(content().string(containsString("Fees: " + mixedInvoice.getFees().toPlainString() + " OMR")))
				.andExpect(content().string(containsString("VAT (5%): " + mixedInvoice.getVat().toPlainString() + " OMR")))
				.andExpect(content().string(containsString("Total: " + mixedInvoice.getTotal().toPlainString() + " OMR")));
	}
}

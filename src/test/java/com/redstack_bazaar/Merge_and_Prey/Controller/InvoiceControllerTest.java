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
import org.springframework.http.MediaType;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InvoiceControllerTest {

	@TempDir
	Path tempDir;

	private InvoiceRepository invoiceRepository;
	private InvoiceNumberGenerator invoiceNumberGenerator;
	private InvoiceFileService invoiceFileService;
	private MockMvc mockMvc;

	private UUID ownerId;
	private UUID invoiceId;
	private Invoice invoice;

	// Sets up MockMvc, a persisted invoice fixture, and its generated text file
	@BeforeEach
	void setUp() {
		invoiceRepository = mock(InvoiceRepository.class);
		invoiceNumberGenerator = mock(InvoiceNumberGenerator.class);
		invoiceFileService = spy(new InvoiceFileService(tempDir));
		CategoryFeeCalculator feeCalculator = new DefaultCategoryFeeCalculator();
		InvoiceService invoiceService = new InvoiceService(
				invoiceRepository,
				invoiceNumberGenerator,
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

	// Verifies POST /api/invoices accepts GenerateInvoiceRequest and returns InvoiceResponse
	@Test
	void generateInvoiceEndpointReturnsCreatedResponse() throws Exception {
		UUID orderId = UUID.randomUUID();
		UUID customerId = UUID.randomUUID();
		when(invoiceRepository.findByOrderId(orderId)).thenReturn(Optional.empty());
		when(invoiceNumberGenerator.nextInvoiceNumber()).thenReturn("INV-2026-000124");
		when(invoiceRepository.saveAndFlush(any(Invoice.class))).thenAnswer(inv -> {
			Invoice saved = inv.getArgument(0);
			saved.setId(UUID.randomUUID());
			return saved;
		});

		String body = """
				{
				  "orderId": "%s",
				  "customerId": "%s",
				  "lines": [
				    {"itemName": "Wireless Mouse", "category": "ELECTRONICS", "quantity": 2, "unitPrice": 12.345}
				  ]
				}
				""".formatted(orderId, customerId);

		mockMvc.perform(post("/api/invoices")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.invoiceNumber").value("INV-2026-000124"))
				.andExpect(jsonPath("$.subtotal").value(24.690))
				.andExpect(jsonPath("$.fees").value(0.494))
				.andExpect(jsonPath("$.vat").value(1.259))
				.andExpect(jsonPath("$.total").value(26.443));
	}
}

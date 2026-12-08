package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.GenerateInvoiceRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import com.redstack_bazaar.Merge_and_Prey.repository.InvoiceRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Coordinates transactional invoice creation during checkout and authorized retrieval.
 */
@Service
public class InvoiceService {

	private final InvoiceRepository invoiceRepository;
	private final InvoiceNumberGenerator invoiceNumberGenerator;
	private final CategoryFeeCalculator categoryFeeCalculator;
	private final ApplicationEventPublisher eventPublisher;

	// Injects repository, numbering, category fee rules, and event publisher
	public InvoiceService(
			InvoiceRepository invoiceRepository,
			InvoiceNumberGenerator invoiceNumberGenerator,
			CategoryFeeCalculator categoryFeeCalculator,
			ApplicationEventPublisher eventPublisher) {
		this.invoiceRepository = invoiceRepository;
		this.invoiceNumberGenerator = invoiceNumberGenerator;
		this.categoryFeeCalculator = categoryFeeCalculator;
		this.eventPublisher = eventPublisher;
	}

	// Generates an invoice from a request DTO and maps the result to a response DTO
	@Transactional
	public InvoiceResponse generateInvoice(GenerateInvoiceRequest request) {
		Invoice invoice = generateInvoiceForOrder(request.orderId(), request.customerId(), request.lines());
		return InvoiceResponse.from(invoice);
	}

	// Creates and persists one invoice inside the checkout transaction and queues post-commit file output
	@Transactional
	public Invoice generateInvoiceForOrder(UUID orderId, UUID customerId, List<InvoiceLineItem> lines) {
		Optional<Invoice> existing = invoiceRepository.findByOrderId(orderId);
		if (existing.isPresent()) {
			return existing.get();
		}

		String invoiceNumber = invoiceNumberGenerator.nextInvoiceNumber();
		Invoice invoice = InvoiceBuilder.create()
				.orderId(orderId)
				.customerId(customerId)
				.invoiceNumber(invoiceNumber)
				.filePath("invoices/" + invoiceNumber + ".txt")
				.feeCalculator(categoryFeeCalculator)
				.addLines(lines)
				.build();

		Invoice saved = invoiceRepository.saveAndFlush(invoice);
		eventPublisher.publishEvent(new InvoiceCreatedEvent(saved, List.copyOf(lines)));
		return saved;
	}

	// Loads an invoice and verifies customer ownership or admin access before file resolution
	@Transactional(readOnly = true)
	public Invoice getAuthorizedInvoice(UUID invoiceId, UUID requesterId, boolean isAdmin) {
		Invoice invoice = invoiceRepository.findById(invoiceId)
				.orElseThrow(() -> new InvoiceNotFoundException(invoiceId));

		if (!isAdmin && (requesterId == null || !requesterId.equals(invoice.getCustomerId()))) {
			throw new AccessDeniedException("You do not have permission to access this invoice");
		}
		return invoice;
	}
}

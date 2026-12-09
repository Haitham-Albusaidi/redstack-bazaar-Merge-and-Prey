package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.GenerateInvoiceRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.CustomerOrder;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import com.redstack_bazaar.Merge_and_Prey.category.CategoryRuleRegistry;
import com.redstack_bazaar.Merge_and_Prey.repository.CustomerOrderRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.InvoiceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Handles invoice calculation, Oracle-sequence numbering, transactional persistence,
 * post-commit text file generation, and authorized invoice retrieval.
 *
 * <p>OMR Rounding Policy:
 * <ul>
 *   <li>Scale: 3 decimal places (baisa precision) with {@link RoundingMode#HALF_UP}.</li>
 *   <li>Subtotal: sum of rounded line totals.</li>
 *   <li>Fees: sum of per-line category fees rounded to 3 decimals.</li>
 *   <li>VAT base: {@code subtotal + fees}, taxed at 5% ({@code 0.05}) and rounded to 3 decimals.</li>
 *   <li>Total: {@code subtotal + fees + vat} at 3 decimals.</li>
 * </ul>
 */
@Service
public class InvoiceService {

	public static final int OMR_SCALE = 3;
	public static final RoundingMode OMR_ROUNDING = RoundingMode.HALF_UP;
	public static final BigDecimal VAT_RATE = new BigDecimal("0.05");

	private static final String INVOICES_PREFIX = "invoices/";

	private final InvoiceRepository invoiceRepository;
	private final CustomerOrderRepository customerOrderRepository;
	private final ApplicationEventPublisher eventPublisher;
	private final Path invoicesRoot;
	private final Clock clock;
	private final CategoryRuleRegistry categoryRuleRegistry;

	// Injects repository, event publisher, and invoices directory for Spring
	@Autowired
	public InvoiceService(
			InvoiceRepository invoiceRepository,
			CustomerOrderRepository customerOrderRepository,
			ApplicationEventPublisher eventPublisher,
			CategoryRuleRegistry categoryRuleRegistry,
			@Value("${app.invoices.dir:invoices}") String invoicesDir) {
		this(invoiceRepository, customerOrderRepository, eventPublisher, Path.of(invoicesDir), Clock.systemUTC(), categoryRuleRegistry);
	}

	// Creates the service with injectable root path and clock for unit tests
	public InvoiceService(
			InvoiceRepository invoiceRepository,
			CustomerOrderRepository customerOrderRepository,
			ApplicationEventPublisher eventPublisher,
			Path invoicesRoot,
			Clock clock,
			CategoryRuleRegistry categoryRuleRegistry) {
		this.invoiceRepository = invoiceRepository;
		this.customerOrderRepository = customerOrderRepository;
		this.eventPublisher = eventPublisher;
		this.invoicesRoot = invoicesRoot.toAbsolutePath().normalize();
		this.clock = clock;
		this.categoryRuleRegistry = categoryRuleRegistry;
	}

	// Creates and persists one invoice inside the checkout transaction and queues post-commit file output
	@Transactional
	public InvoiceResponse generateInvoiceForOrder(GenerateInvoiceRequest request) {
		Objects.requireNonNull(request, "request must not be null");
		Optional<Invoice> existing = invoiceRepository.findByOrderId(request.orderId());
		if (existing.isPresent()) {
			return InvoiceResponse.from(existing.get());
		}

		CustomerOrder order = customerOrderRepository.findById(request.orderId())
				.orElseThrow(() -> new OrderService.OrderNotFoundException(request.orderId()));

		String invoiceNumber = nextInvoiceNumber();
		Invoice invoice = builder(categoryRuleRegistry)
				.order(order)
				.invoiceNumber(invoiceNumber)
				.filePath(INVOICES_PREFIX + invoiceNumber + ".txt")
				.addLines(request.lines())
				.build();

		Invoice saved = invoiceRepository.saveAndFlush(invoice);
		InvoiceResponse response = InvoiceResponse.from(saved);
		eventPublisher.publishEvent(new InvoiceCreatedEvent(response, request.lines()));
		return response;
	}

	// Loads an invoice and verifies customer ownership or admin access before file resolution
	@Transactional(readOnly = true)
	public InvoiceResponse getAuthorizedInvoice(UUID invoiceId, UUID requesterId, boolean isAdmin) {
		Invoice invoice = invoiceRepository.findById(invoiceId)
				.orElseThrow(() -> new InvoiceNotFoundException(invoiceId));

		UUID ownerId = invoice.getOrder() != null && invoice.getOrder().getCustomer() != null
				? invoice.getOrder().getCustomer().getId()
				: null;
		if (!isAdmin && (requesterId == null || !requesterId.equals(ownerId))) {
			throw new AccessDeniedException("You do not have permission to access this invoice");
		}
		return InvoiceResponse.from(invoice);
	}

	// Allocates the next invoice number from the Oracle sequence in INV-YYYY-XXXXXX format
	@Transactional
	public String nextInvoiceNumber() {
		int year = Year.now(clock).getValue();
		long sequence = nextSequenceValue();
		return formatInvoiceNumber(year, sequence);
	}

	// Formats a year and sequence number as INV-YYYY-XXXXXX
	public static String formatInvoiceNumber(int year, long sequence) {
		if (sequence <= 0) {
			throw new IllegalArgumentException("sequence must be positive");
		}
		return String.format("INV-%04d-%06d", year, sequence);
	}

	// Writes the invoice text file only after the database transaction commits
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void onInvoiceCreated(InvoiceCreatedEvent event) {
		writeInvoiceFile(event.invoice(), event.lines());
	}

	// Safely writes or retries writing the invoice text file from committed data
	public Path writeInvoiceFile(Invoice invoice, List<InvoiceLineItem> lines) {
		return writeInvoiceFile(InvoiceResponse.from(invoice), lines);
	}

	// Safely writes or retries writing the invoice text file from a committed invoice DTO
	public Path writeInvoiceFile(InvoiceResponse invoice, List<InvoiceLineItem> lines) {
		Path targetPath = resolveSafePath(invoice.filePath());
		try {
			Files.createDirectories(targetPath.getParent());
			Path tempFile = Files.createTempFile(targetPath.getParent(), "invoice-", ".tmp");
			Files.writeString(tempFile, renderInvoiceText(invoice, lines), StandardCharsets.UTF_8);
			moveReplacing(tempFile, targetPath);
			return targetPath;
		} catch (IOException ex) {
			throw new UncheckedIOException("Failed to write invoice file: " + targetPath, ex);
		}
	}

	// Resolves a stored relative path under invoices/ while preventing path traversal
	public Path resolveSafePath(String storedFilePath) {
		if (storedFilePath == null || storedFilePath.isBlank()) {
			throw new IllegalArgumentException("Invoice file path must not be blank");
		}
		String relative = storedFilePath.replace('\\', '/');
		if (relative.startsWith(INVOICES_PREFIX)) {
			relative = relative.substring(INVOICES_PREFIX.length());
		}
		Path resolved = invoicesRoot.resolve(relative).normalize();
		if (!resolved.startsWith(invoicesRoot) || resolved.equals(invoicesRoot)) {
			throw new SecurityException("Invalid invoice file path: " + storedFilePath);
		}
		return resolved;
	}

	// Formats the plain-text invoice body with line items and 3-decimal OMR totals
	public String renderInvoiceText(Invoice invoice, List<InvoiceLineItem> lines) {
		return renderInvoiceText(InvoiceResponse.from(invoice), lines);
	}

	// Formats the plain-text invoice body from an InvoiceResponse DTO with 3-decimal OMR totals
	public String renderInvoiceText(InvoiceResponse invoice, List<InvoiceLineItem> lines) {
		StringBuilder sb = new StringBuilder();
		sb.append("Invoice Number: ").append(invoice.invoiceNumber()).append('\n');
		sb.append("Order ID: ").append(invoice.orderId()).append('\n');
		sb.append("Customer ID: ").append(invoice.customerId()).append('\n');
		sb.append("Issued At: ").append(invoice.issuedAt()).append('\n');
		sb.append('\n');
		sb.append("Items:\n");
		for (InvoiceLineItem line : lines) {
			BigDecimal unitPrice = roundOmr(line.unitPrice());
			BigDecimal lineTotal = roundOmr(line.lineTotal());
			sb.append("- ")
					.append(line.itemName())
					.append(" [").append(line.category().name()).append("]")
					.append(" x ").append(line.quantity())
					.append(" @ ").append(unitPrice.toPlainString()).append(" OMR")
					.append(" = ").append(lineTotal.toPlainString()).append(" OMR")
					.append('\n');
		}
		sb.append('\n');
		sb.append("Subtotal: ").append(roundOmr(invoice.subtotal()).toPlainString()).append(" OMR\n");
		sb.append("Fees: ").append(roundOmr(invoice.fees()).toPlainString()).append(" OMR\n");
		sb.append("VAT (5%): ").append(roundOmr(invoice.vat()).toPlainString()).append(" OMR\n");
		sb.append("Total: ").append(roundOmr(invoice.total()).toPlainString()).append(" OMR\n");
		return sb.toString();
	}

	// Rounds a monetary value according to the OMR 3-decimal policy
	public static BigDecimal roundOmr(BigDecimal amount) {
		return amount.setScale(OMR_SCALE, OMR_ROUNDING);
	}

	// Creates a new chained invoice builder backed by a default CategoryRuleRegistry
	public static Builder builder() {
		return builder(new CategoryRuleRegistry());
	}

	// Creates a new chained invoice builder backed by the given CategoryRuleRegistry
	public static Builder builder(CategoryRuleRegistry categoryRuleRegistry) {
		return new Builder().feeCalculator(feeCalculator(categoryRuleRegistry));
	}

	// Builds a CategoryFeeCalculator backed by CategoryRuleRegistry
	public static CategoryFeeCalculator feeCalculator(CategoryRuleRegistry categoryRuleRegistry) {
		Objects.requireNonNull(categoryRuleRegistry, "categoryRuleRegistry must not be null");
		return line -> categoryRuleRegistry.getRule(line.category()).extraFee(line.lineTotal());
	}

	// Queries the Oracle sequence for the next invoice sequence value
	private long nextSequenceValue() {
		Long value = invoiceRepository.nextInvoiceSequenceValue();
		if (value == null) {
			throw new IllegalStateException("Oracle sequence invoice_number_seq returned null");
		}
		return value;
	}

	// Atomically moves the temp file into place, falling back if atomic move is unsupported
	private void moveReplacing(Path source, Path target) throws IOException {
		try {
			Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} catch (AtomicMoveNotSupportedException ex) {
			Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	/**
	 * Strategy for calculating per-line category fees (integration point for Issue #14).
	 */
	@FunctionalInterface
	public interface CategoryFeeCalculator {

		// Calculates the category fee for a single order line
		BigDecimal calculateLineFee(InvoiceLineItem lineItem);
	}

	/**
	 * Chained builder for assembling an {@link Invoice} from stored order lines.
	 */
	public static class Builder {

		private CustomerOrder order;
		private String invoiceNumber;
		private String filePath;
		private LocalDateTime issuedAt;
		private CategoryFeeCalculator feeCalculator = InvoiceService.feeCalculator(new CategoryRuleRegistry());
		private final List<InvoiceLineItem> lines = new ArrayList<>();

		// Sets the linked CustomerOrder
		public Builder order(CustomerOrder order) {
			this.order = order;
			return this;
		}

		// Sets the generated invoice number
		public Builder invoiceNumber(String invoiceNumber) {
			this.invoiceNumber = invoiceNumber;
			return this;
		}

		// Sets the relative file path under invoices/
		public Builder filePath(String filePath) {
			this.filePath = filePath;
			return this;
		}

		// Sets the invoice issued timestamp
		public Builder issuedAt(LocalDateTime issuedAt) {
			this.issuedAt = issuedAt;
			return this;
		}

		// Sets a custom category fee calculator
		public Builder feeCalculator(CategoryFeeCalculator feeCalculator) {
			this.feeCalculator = Objects.requireNonNull(feeCalculator, "feeCalculator must not be null");
			return this;
		}

		// Adds a single order line item
		public Builder addLine(InvoiceLineItem lineItem) {
			this.lines.add(Objects.requireNonNull(lineItem, "lineItem must not be null"));
			return this;
		}

		// Adds all order line items
		public Builder addLines(List<InvoiceLineItem> lineItems) {
			Objects.requireNonNull(lineItems, "lineItems must not be null");
			lineItems.forEach(this::addLine);
			return this;
		}

		// Builds the Invoice with calculated subtotal, fees, 5% VAT, and total
		public Invoice build() {
			Objects.requireNonNull(order, "order must not be null");
			if (invoiceNumber == null || invoiceNumber.isBlank()) {
				throw new IllegalStateException("invoiceNumber must not be blank");
			}
			if (lines.isEmpty()) {
				throw new IllegalStateException("Invoice requires at least one line item");
			}

			BigDecimal subtotal = BigDecimal.ZERO.setScale(OMR_SCALE, OMR_ROUNDING);
			BigDecimal fees = BigDecimal.ZERO.setScale(OMR_SCALE, OMR_ROUNDING);

			for (InvoiceLineItem line : lines) {
				subtotal = subtotal.add(roundOmr(line.lineTotal()));
				fees = fees.add(roundOmr(feeCalculator.calculateLineFee(line)));
			}

			BigDecimal vatBase = subtotal.add(fees);
			BigDecimal vat = roundOmr(vatBase.multiply(VAT_RATE));
			BigDecimal total = roundOmr(vatBase.add(vat));

			LocalDateTime effectiveIssuedAt = issuedAt != null ? issuedAt : LocalDateTime.now();
			String effectiveFilePath = (filePath != null && !filePath.isBlank())
					? filePath
					: INVOICES_PREFIX + invoiceNumber + ".txt";

			return new Invoice(
					order,
					invoiceNumber,
					subtotal,
					fees,
					vat,
					total,
					effectiveFilePath,
					effectiveIssuedAt
			);
		}
	}

	/**
	 * Domain event published when an invoice is persisted and ready for post-commit file output.
	 */
	public record InvoiceCreatedEvent(
			InvoiceResponse invoice,
			List<InvoiceLineItem> lines
	) {
	}

	/**
	 * Thrown when an invoice cannot be found for the requested ID.
	 */
	public static class InvoiceNotFoundException extends RuntimeException {

		// Creates an exception for a missing invoice ID
		public InvoiceNotFoundException(UUID invoiceId) {
			super("Invoice not found: " + invoiceId);
		}
	}
}

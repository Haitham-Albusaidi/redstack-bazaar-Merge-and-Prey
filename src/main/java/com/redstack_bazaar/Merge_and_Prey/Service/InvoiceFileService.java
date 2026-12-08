package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * Renders, publishes after commit, and resolves invoice text files under invoices/.
 */
@Service
public class InvoiceFileService {

	private static final String INVOICES_PREFIX = "invoices/";

	private final Path invoicesRoot;

	// Creates the file service using the configured invoices directory
	@Autowired
	public InvoiceFileService(@Value("${app.invoices.dir:invoices}") String invoicesDir) {
		this(Path.of(invoicesDir));
	}

	// Creates the file service rooted at the given path
	public InvoiceFileService(Path invoicesRoot) {
		this.invoicesRoot = invoicesRoot.toAbsolutePath().normalize();
	}

	// Writes the invoice text file only after the database transaction commits
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void onInvoiceCreated(InvoiceCreatedEvent event) {
		writeInvoiceFile(event.invoice(), event.lines());
	}

	// Safely writes or retries writing the invoice text file from committed data
	public Path writeInvoiceFile(Invoice invoice, List<InvoiceLineItem> lines) {
		Path targetPath = resolveSafePath(invoice.getFilePath());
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
		StringBuilder sb = new StringBuilder();
		sb.append("Invoice Number: ").append(invoice.getInvoiceNumber()).append('\n');
		sb.append("Order ID: ").append(invoice.getOrderId()).append('\n');
		sb.append("Customer ID: ").append(invoice.getCustomerId()).append('\n');
		sb.append("Issued At: ").append(invoice.getIssuedAt()).append('\n');
		sb.append('\n');
		sb.append("Items:\n");
		for (InvoiceLineItem line : lines) {
			BigDecimal unitPrice = InvoiceBuilder.roundOmr(line.unitPrice());
			BigDecimal lineTotal = InvoiceBuilder.roundOmr(line.lineTotal());
			sb.append("- ")
					.append(line.itemName())
					.append(" [").append(line.category()).append("]")
					.append(" x ").append(line.quantity())
					.append(" @ ").append(unitPrice.toPlainString()).append(" OMR")
					.append(" = ").append(lineTotal.toPlainString()).append(" OMR")
					.append('\n');
		}
		sb.append('\n');
		sb.append("Subtotal: ").append(InvoiceBuilder.roundOmr(invoice.getSubtotal()).toPlainString()).append(" OMR\n");
		sb.append("Fees: ").append(InvoiceBuilder.roundOmr(invoice.getFees()).toPlainString()).append(" OMR\n");
		sb.append("VAT (5%): ").append(InvoiceBuilder.roundOmr(invoice.getVat()).toPlainString()).append(" OMR\n");
		sb.append("Total: ").append(InvoiceBuilder.roundOmr(invoice.getTotal()).toPlainString()).append(" OMR\n");
		return sb.toString();
	}

	// Atomically moves the temp file into place, falling back if atomic move is unsupported
	private void moveReplacing(Path source, Path target) throws IOException {
		try {
			Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} catch (AtomicMoveNotSupportedException ex) {
			Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
		}
	}
}

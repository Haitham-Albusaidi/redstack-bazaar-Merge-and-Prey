package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Chained builder for assembling an {@link Invoice} using the OMR 3-decimal rounding policy.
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
public class InvoiceBuilder {

	public static final int OMR_SCALE = 3;
	public static final RoundingMode OMR_ROUNDING = RoundingMode.HALF_UP;
	public static final BigDecimal VAT_RATE = new BigDecimal("0.05");

	private UUID orderId;
	private UUID customerId;
	private String invoiceNumber;
	private String filePath;
	private Instant issuedAt;
	private CategoryFeeCalculator feeCalculator;
	private final List<InvoiceLineItem> lines = new ArrayList<>();

	// Creates a new chained invoice builder
	public static InvoiceBuilder create() {
		return new InvoiceBuilder();
	}

	// Sets the linked order ID
	public InvoiceBuilder orderId(UUID orderId) {
		this.orderId = orderId;
		return this;
	}

	// Sets the owning customer ID
	public InvoiceBuilder customerId(UUID customerId) {
		this.customerId = customerId;
		return this;
	}

	// Sets the generated invoice number
	public InvoiceBuilder invoiceNumber(String invoiceNumber) {
		this.invoiceNumber = invoiceNumber;
		return this;
	}

	// Sets the relative file path under invoices/
	public InvoiceBuilder filePath(String filePath) {
		this.filePath = filePath;
		return this;
	}

	// Sets the invoice issued timestamp
	public InvoiceBuilder issuedAt(Instant issuedAt) {
		this.issuedAt = issuedAt;
		return this;
	}

	// Sets the category fee calculator
	public InvoiceBuilder feeCalculator(CategoryFeeCalculator feeCalculator) {
		this.feeCalculator = feeCalculator;
		return this;
	}

	// Adds a single order line item
	public InvoiceBuilder addLine(InvoiceLineItem lineItem) {
		this.lines.add(Objects.requireNonNull(lineItem, "lineItem must not be null"));
		return this;
	}

	// Adds all order line items
	public InvoiceBuilder addLines(List<InvoiceLineItem> lineItems) {
		Objects.requireNonNull(lineItems, "lineItems must not be null");
		lineItems.forEach(this::addLine);
		return this;
	}

	// Rounds a monetary value according to the OMR 3-decimal policy
	public static BigDecimal roundOmr(BigDecimal amount) {
		return amount.setScale(OMR_SCALE, OMR_ROUNDING);
	}

	// Builds the Invoice with calculated subtotal, fees, 5% VAT, and total
	public Invoice build() {
		Objects.requireNonNull(orderId, "orderId must not be null");
		Objects.requireNonNull(customerId, "customerId must not be null");
		if (invoiceNumber == null || invoiceNumber.isBlank()) {
			throw new IllegalStateException("invoiceNumber must not be blank");
		}
		if (lines.isEmpty()) {
			throw new IllegalStateException("Invoice requires at least one line item");
		}

		CategoryFeeCalculator calculator = feeCalculator != null
				? feeCalculator
				: new DefaultCategoryFeeCalculator();

		BigDecimal subtotal = BigDecimal.ZERO.setScale(OMR_SCALE, OMR_ROUNDING);
		BigDecimal fees = BigDecimal.ZERO.setScale(OMR_SCALE, OMR_ROUNDING);

		for (InvoiceLineItem line : lines) {
			subtotal = subtotal.add(roundOmr(line.lineTotal()));
			fees = fees.add(roundOmr(calculator.calculateLineFee(line)));
		}

		BigDecimal vatBase = subtotal.add(fees);
		BigDecimal vat = roundOmr(vatBase.multiply(VAT_RATE));
		BigDecimal total = roundOmr(vatBase.add(vat));

		Instant effectiveIssuedAt = issuedAt != null ? issuedAt : Instant.now();
		String effectiveFilePath = (filePath != null && !filePath.isBlank())
				? filePath
				: "invoices/" + invoiceNumber + ".txt";

		return new Invoice(
				orderId,
				customerId,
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

package com.redstack_bazaar.Merge_and_Prey.Entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents a billing invoice issued for a customer order.
 */
@Entity
@Table(name = "invoices")
public class Invoice {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", updatable = false, nullable = false)
	private UUID id;

	@Column(name = "order_id", nullable = false, unique = true)
	private UUID orderId;

	@Column(name = "customer_id", nullable = false)
	private UUID customerId;

	@Column(name = "invoice_number", nullable = false, unique = true, length = 64)
	private String invoiceNumber;

	@Column(name = "subtotal", nullable = false, precision = 19, scale = 3)
	private BigDecimal subtotal;

	@Column(name = "fees", nullable = false, precision = 19, scale = 3)
	private BigDecimal fees;

	@Column(name = "vat", nullable = false, precision = 19, scale = 3)
	private BigDecimal vat;

	@Column(name = "total", nullable = false, precision = 19, scale = 3)
	private BigDecimal total;

	@Column(name = "file_path", length = 500)
	private String filePath;

	@Column(name = "issued_at", nullable = false)
	private Instant issuedAt;

	// TODO(#6): Link one-to-one with CustomerOrder once Issue #6 is merged:
	// @OneToOne(optional = false)
	// @JoinColumn(name = "order_id", nullable = false, unique = true)
	// private CustomerOrder order;

	// Default JPA constructor
	protected Invoice() {
	}

	// Creates a new Invoice instance for chained building
	public static Invoice builder() {
		return new Invoice();
	}

	// Creates an invoice with all billing fields
	public Invoice(
			String invoiceNumber,
			BigDecimal subtotal,
			BigDecimal fees,
			BigDecimal vat,
			BigDecimal total,
			String filePath,
			Instant issuedAt) {
		this(null, null, invoiceNumber, subtotal, fees, vat, total, filePath, issuedAt);
	}

	// Creates an invoice with order and customer ownership references
	public Invoice(
			UUID orderId,
			UUID customerId,
			String invoiceNumber,
			BigDecimal subtotal,
			BigDecimal fees,
			BigDecimal vat,
			BigDecimal total,
			String filePath,
			Instant issuedAt) {
		this.orderId = orderId;
		this.customerId = customerId;
		this.invoiceNumber = invoiceNumber;
		this.subtotal = subtotal;
		this.fees = fees;
		this.vat = vat;
		this.total = total;
		this.filePath = filePath;
		this.issuedAt = issuedAt;
	}

	// Sets issuedAt automatically when persisting if not provided
	@PrePersist
	void onPrePersist() {
		if (issuedAt == null) {
			issuedAt = Instant.now();
		}
	}

	// Returns the invoice UUID
	public UUID getId() {
		return id;
	}

	// Sets the invoice UUID
	public void setId(UUID id) {
		this.id = id;
	}

	// Returns the linked order UUID
	public UUID getOrderId() {
		return orderId;
	}

	// Sets the linked order UUID
	public void setOrderId(UUID orderId) {
		this.orderId = orderId;
	}

	// Returns the owning customer UUID
	public UUID getCustomerId() {
		return customerId;
	}

	// Sets the owning customer UUID
	public void setCustomerId(UUID customerId) {
		this.customerId = customerId;
	}

	// Returns the unique invoice number
	public String getInvoiceNumber() {
		return invoiceNumber;
	}

	// Sets the unique invoice number
	public void setInvoiceNumber(String invoiceNumber) {
		this.invoiceNumber = invoiceNumber;
	}

	// Returns the order subtotal before fees and VAT
	public BigDecimal getSubtotal() {
		return subtotal;
	}

	// Sets the order subtotal
	public void setSubtotal(BigDecimal subtotal) {
		this.subtotal = subtotal;
	}

	// Returns the applied fees
	public BigDecimal getFees() {
		return fees;
	}

	// Sets the applied fees
	public void setFees(BigDecimal fees) {
		this.fees = fees;
	}

	// Returns the VAT amount
	public BigDecimal getVat() {
		return vat;
	}

	// Sets the VAT amount
	public void setVat(BigDecimal vat) {
		this.vat = vat;
	}

	// Returns the final total amount
	public BigDecimal getTotal() {
		return total;
	}

	// Sets the final total amount
	public void setTotal(BigDecimal total) {
		this.total = total;
	}

	// Returns the stored invoice file path
	public String getFilePath() {
		return filePath;
	}

	// Sets the stored invoice file path
	public void setFilePath(String filePath) {
		this.filePath = filePath;
	}

	// Returns when the invoice was issued
	public Instant getIssuedAt() {
		return issuedAt;
	}

	// Sets when the invoice was issued
	public void setIssuedAt(Instant issuedAt) {
		this.issuedAt = issuedAt;
	}

	// Chains the order ID onto this invoice
	public Invoice orderId(UUID orderId) {
		this.orderId = orderId;
		return this;
	}

	// Chains the customer ID onto this invoice
	public Invoice customerId(UUID customerId) {
		this.customerId = customerId;
		return this;
	}

	// Chains the invoice number onto this invoice
	public Invoice invoiceNumber(String invoiceNumber) {
		this.invoiceNumber = invoiceNumber;
		return this;
	}

	// Chains the subtotal onto this invoice
	public Invoice subtotal(BigDecimal subtotal) {
		this.subtotal = subtotal;
		return this;
	}

	// Chains the fees onto this invoice
	public Invoice fees(BigDecimal fees) {
		this.fees = fees;
		return this;
	}

	// Chains the VAT onto this invoice
	public Invoice vat(BigDecimal vat) {
		this.vat = vat;
		return this;
	}

	// Chains the total onto this invoice
	public Invoice total(BigDecimal total) {
		this.total = total;
		return this;
	}

	// Chains the file path onto this invoice
	public Invoice filePath(String filePath) {
		this.filePath = filePath;
		return this;
	}

	// Chains the issued timestamp onto this invoice
	public Invoice issuedAt(Instant issuedAt) {
		this.issuedAt = issuedAt;
		return this;
	}

	// Compares persisted invoices by UUID
	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof Invoice other)) {
			return false;
		}
		return id != null && Objects.equals(id, other.id);
	}

	// Keeps hashCode consistent across JPA entity states
	@Override
	public int hashCode() {
		return getClass().hashCode();
	}
}

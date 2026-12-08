package com.redstack_bazaar.Merge_and_Prey.Entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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

	@NotBlank
	@Size(max = 32)
	@Column(name = "invoice_number", nullable = false, unique = true, length = 32)
	private String invoiceNumber;

	@NotNull
	@PositiveOrZero
	@Digits(integer = 16, fraction = 3)
	@Column(name = "subtotal", nullable = false, precision = 19, scale = 3)
	private BigDecimal subtotal;

	@NotNull
	@PositiveOrZero
	@Digits(integer = 16, fraction = 3)
	@Column(name = "fees", nullable = false, precision = 19, scale = 3)
	private BigDecimal fees;

	@NotNull
	@PositiveOrZero
	@Digits(integer = 16, fraction = 3)
	@Column(name = "vat", nullable = false, precision = 19, scale = 3)
	private BigDecimal vat;

	@NotNull
	@PositiveOrZero
	@Digits(integer = 16, fraction = 3)
	@Column(name = "total", nullable = false, precision = 19, scale = 3)
	private BigDecimal total;

	@NotBlank
	@Size(max = 512)
	@Column(name = "file_path", nullable = false, length = 512)
	private String filePath;

	@NotNull
	@Column(name = "issued_at", nullable = false)
	private LocalDateTime issuedAt;

	@NotNull
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false, unique = true)
	private CustomerOrder order;

	// Default JPA constructor
	protected Invoice() {
	}

	// Creates an invoice with all billing fields and linked customer order
	public Invoice(
			CustomerOrder order,
			String invoiceNumber,
			BigDecimal subtotal,
			BigDecimal fees,
			BigDecimal vat,
			BigDecimal total,
			String filePath,
			LocalDateTime issuedAt) {
		this.order = order;
		this.invoiceNumber = invoiceNumber;
		this.subtotal = subtotal;
		this.fees = fees;
		this.vat = vat;
		this.total = total;
		this.filePath = filePath;
		this.issuedAt = issuedAt;
	}

	// Sets issuedAt server-side when persisting if not provided
	@PrePersist
	void onPrePersist() {
		if (issuedAt == null) {
			issuedAt = LocalDateTime.now();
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

	// Returns the linked CustomerOrder
	public CustomerOrder getOrder() {
		return order;
	}

	// Links this invoice one-to-one with a CustomerOrder
	public void setOrder(CustomerOrder order) {
		this.order = order;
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
	public LocalDateTime getIssuedAt() {
		return issuedAt;
	}

	// Sets when the invoice was issued
	public void setIssuedAt(LocalDateTime issuedAt) {
		this.issuedAt = issuedAt;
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

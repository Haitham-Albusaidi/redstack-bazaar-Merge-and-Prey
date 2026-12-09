package com.redstack_bazaar.Merge_and_Prey.Entities;

import com.redstack_bazaar.Merge_and_Prey.enums.OrderStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "customer_orders")
public class CustomerOrder {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", updatable = false, nullable = false)
	private UUID id;

	@NotNull
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "customer_id", nullable = false)
	private AppUser customer;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private OrderStatus status = OrderStatus.PLACED;

	@NotNull
	@Column(name = "placed_at", nullable = false)
	private LocalDateTime placedAt;

	@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<OrderItem> items = new ArrayList<>();

	protected CustomerOrder() {
	}

	public CustomerOrder(AppUser customer) {
		this.customer = customer;
	}

	@PrePersist
	void onPrePersist() {
		if (placedAt == null) {
			placedAt = LocalDateTime.now();
		}
	}

	public UUID getId() {
		return id;
	}

	public AppUser getCustomer() {
		return customer;
	}

	public OrderStatus getStatus() {
		return status;
	}

	// Updates the order status after transition validation.
	public void setStatus(OrderStatus status) {
		this.status = status;
	}

	public LocalDateTime getPlacedAt() {
		return placedAt;
	}

	public List<OrderItem> getItems() {
		return items;
	}

	public void addItem(OrderItem item) {
		if (item == null) {
			throw new IllegalArgumentException("item must not be null");
		}
		if (!items.contains(item)) {
			items.add(item);
		}
		item.setOrder(this);
	}

	public BigDecimal total() {
		BigDecimal total = BigDecimal.ZERO;
		for (OrderItem item : items) {
			total = total.add(item.lineTotal());
		}
		return total;
	}
}

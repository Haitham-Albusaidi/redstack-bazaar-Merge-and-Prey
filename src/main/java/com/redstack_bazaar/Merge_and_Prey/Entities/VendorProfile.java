package com.redstack_bazaar.Merge_and_Prey.Entities;

import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents the shop of a vendor user, which must be approved before selling.
 */
@Entity
@Table(name = "vendor_profiles")
public class VendorProfile {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", updatable = false, nullable = false)
	private UUID id;

	@NotBlank
	@Size(max = 120)
	@Column(name = "shop_name", nullable = false, length = 120)
	private String shopName;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private VendorStatus status = VendorStatus.PENDING;

	@NotNull
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, unique = true)
	private AppUser user;

	// Default JPA constructor
	protected VendorProfile() {
	}

	// Creates a new vendor profile for a user, starting as PENDING
	public VendorProfile(String shopName, AppUser user) {
		this.shopName = shopName;
		this.user = user;
		this.status = VendorStatus.PENDING;
	}

	// Makes sure a new profile is saved as PENDING if no status was set
	@PrePersist
	void onPrePersist() {
		if (status == null) {
			status = VendorStatus.PENDING;
		}
	}

	// Returns the vendor profile UUID
	public UUID getId() {
		return id;
	}

	// Sets the vendor profile UUID
	public void setId(UUID id) {
		this.id = id;
	}

	// Returns the shop name
	public String getShopName() {
		return shopName;
	}

	// Sets the shop name
	public void setShopName(String shopName) {
		this.shopName = shopName;
	}

	// Returns the approval status
	public VendorStatus getStatus() {
		return status;
	}

	// Sets the approval status
	public void setStatus(VendorStatus status) {
		this.status = status;
	}

	// Returns the user who owns this shop
	public AppUser getUser() {
		return user;
	}

	// Sets the user who owns this shop
	public void setUser(AppUser user) {
		this.user = user;
	}

	// Compares persisted vendor profiles by UUID
	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof VendorProfile other)) {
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

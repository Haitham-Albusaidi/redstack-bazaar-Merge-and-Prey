package com.redstack_bazaar.Merge_and_Prey.Entities;

import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents a user account of the store: admin, staff, vendor or customer.
 */
@Entity
@Table(name = "app_users")
public class AppUser {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", updatable = false, nullable = false)
	private UUID id;

	@NotBlank
	@Size(max = 120)
	@Column(name = "full_name", nullable = false, length = 120)
	private String fullName;

	@NotBlank
	@Email
	@Size(max = 254)
	@Column(name = "email", nullable = false, unique = true, length = 254)
	private String email;

	@NotBlank
	@Column(name = "password_hash", nullable = false, length = 100)
	private String passwordHash;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(name = "role", nullable = false, length = 20)
	private Role role;

	@NotNull
	@Enumerated(EnumType.STRING)
	@Column(name = "provider", nullable = false, length = 20)
	private AuthProvider provider;

	@Column(name = "enabled", nullable = false)
	private boolean enabled;

	@NotNull
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	// Default JPA constructor
	protected AppUser() {
	}

	// Creates a user with all account fields
	public AppUser(
			String fullName,
			String email,
			String passwordHash,
			Role role,
			AuthProvider provider,
			boolean enabled) {
		this.fullName = fullName;
		this.email = normalizeEmail(email);
		this.passwordHash = passwordHash;
		this.role = role;
		this.provider = provider;
		this.enabled = enabled;
	}

	// Trims and lowercases an email so lookups and the unique check ignore case
	public static String normalizeEmail(String email) {
		return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
	}

	// Sets createdAt and normalizes the email before the first insert
	@PrePersist
	void onPrePersist() {
		if (createdAt == null) {
			createdAt = LocalDateTime.now();
		}
		email = normalizeEmail(email);
	}

	// Keeps the email normalized on every update
	@PreUpdate
	void onPreUpdate() {
		email = normalizeEmail(email);
	}

	// Returns the user UUID
	public UUID getId() {
		return id;
	}

	// Sets the user UUID
	public void setId(UUID id) {
		this.id = id;
	}

	// Returns the full name
	public String getFullName() {
		return fullName;
	}

	// Sets the full name
	public void setFullName(String fullName) {
		this.fullName = fullName;
	}

	// Returns the normalized email
	public String getEmail() {
		return email;
	}

	// Sets the email after normalizing it
	public void setEmail(String email) {
		this.email = normalizeEmail(email);
	}

	// Returns the BCrypt password hash
	public String getPasswordHash() {
		return passwordHash;
	}

	// Sets the BCrypt password hash
	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	// Returns the user role
	public Role getRole() {
		return role;
	}

	// Sets the user role
	public void setRole(Role role) {
		this.role = role;
	}

	// Returns how the user signs in
	public AuthProvider getProvider() {
		return provider;
	}

	// Sets how the user signs in
	public void setProvider(AuthProvider provider) {
		this.provider = provider;
	}

	// Returns whether the account can sign in
	public boolean isEnabled() {
		return enabled;
	}

	// Enables or disables the account
	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	// Returns when the account was created
	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	// Sets when the account was created
	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	// Compares persisted users by UUID
	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof AppUser other)) {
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

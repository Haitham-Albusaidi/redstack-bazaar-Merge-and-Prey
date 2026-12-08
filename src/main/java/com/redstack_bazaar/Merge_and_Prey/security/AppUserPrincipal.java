package com.redstack_bazaar.Merge_and_Prey.security;

import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * The signed-in user as Spring Security sees it.
 * The username is the user UUID, so authentication.getName() returns the user id.
 */
public class AppUserPrincipal implements UserDetails {

	private final UUID id;
	private final String email;
	private final String passwordHash;
	private final Role role;
	private final boolean enabled;

	// Copies the fields Spring Security needs from the entity
	public AppUserPrincipal(AppUser user) {
		this.id = user.getId();
		this.email = user.getEmail();
		this.passwordHash = user.getPasswordHash();
		this.role = user.getRole();
		this.enabled = user.isEnabled();
	}

	// Returns the user UUID
	public UUID getId() {
		return id;
	}

	// Returns the normalized email used to sign in
	public String getEmail() {
		return email;
	}

	// Returns the user role
	public Role getRole() {
		return role;
	}

	// Gives the role as ROLE_ADMIN, ROLE_STAFF, ROLE_VENDOR or ROLE_CUSTOMER for hasRole checks
	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
	}

	// Returns the BCrypt hash that the password is checked against
	@Override
	public String getPassword() {
		return passwordHash;
	}

	// Returns the user UUID as the principal name
	@Override
	public String getUsername() {
		return id.toString();
	}

	// Disabled accounts cannot sign in
	@Override
	public boolean isEnabled() {
		return enabled;
	}
}

package com.redstack_bazaar.Merge_and_Prey.security;

import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Loads users from Oracle by email for HTTP Basic sign-in.
 */
@Service
public class AppUserDetailsService implements UserDetailsService {

	private final AppUserRepository appUserRepository;

	// Injects the user repository
	public AppUserDetailsService(AppUserRepository appUserRepository) {
		this.appUserRepository = appUserRepository;
	}

	// Finds the user by the email typed at sign-in, ignoring case and spaces
	@Override
	public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
		AppUser user = appUserRepository.findByEmail(AppUser.normalizeEmail(email))
				.orElseThrow(() -> new UsernameNotFoundException("Invalid email or password"));
		return new AppUserPrincipal(user);
	}
}

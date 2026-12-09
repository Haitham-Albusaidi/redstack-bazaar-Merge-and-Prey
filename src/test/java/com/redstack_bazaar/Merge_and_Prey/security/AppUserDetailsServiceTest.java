package com.redstack_bazaar.Merge_and_Prey.security;

import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

class AppUserDetailsServiceTest {

	private final AppUserRepository appUserRepository = mock(AppUserRepository.class);
	private final AppUserDetailsService service = new AppUserDetailsService();

	@BeforeEach
	void setUp() {
		setField(service, "appUserRepository", appUserRepository);
	}

	@Test
	void loadsUserByNormalizedEmailWithRoleAndIdAsName() {
		UUID id = UUID.randomUUID();
		AppUser user = new AppUser("Sara", "sara@redstack.om", "hash", Role.CUSTOMER, AuthProvider.LOCAL, true);
		user.setId(id);
		when(appUserRepository.findByEmail("sara@redstack.om")).thenReturn(Optional.of(user));

		UserDetails details = service.loadUserByUsername("  SARA@RedStack.om ");

		assertEquals(id.toString(), details.getUsername());
		assertEquals("hash", details.getPassword());
		assertEquals("ROLE_CUSTOMER", details.getAuthorities().iterator().next().getAuthority());
	}

	@Test
	void disabledUserIsNotEnabled() {
		AppUser user = new AppUser("Sara", "sara@redstack.om", "hash", Role.CUSTOMER, AuthProvider.LOCAL, false);
		user.setId(UUID.randomUUID());
		when(appUserRepository.findByEmail("sara@redstack.om")).thenReturn(Optional.of(user));

		assertFalse(service.loadUserByUsername("sara@redstack.om").isEnabled());
	}

	@Test
	void unknownEmailThrows() {
		when(appUserRepository.findByEmail("nobody@redstack.om")).thenReturn(Optional.empty());

		assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("nobody@redstack.om"));
	}
}

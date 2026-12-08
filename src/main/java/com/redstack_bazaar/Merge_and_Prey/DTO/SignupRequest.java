package com.redstack_bazaar.Merge_and_Prey.DTO;

import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Sign-up body. Role is optional (CUSTOMER by default) and may only be CUSTOMER or VENDOR.
 * Vendors must also send a shopName. Passwords are 8 to 72 characters (the BCrypt limit).
 */
public record SignupRequest(
		@NotBlank @Size(max = 120) String fullName,
		@NotBlank @Email @Size(max = 254) String email,
		@NotBlank @Size(min = 8, max = 72) String password,
		Role role,
		@Size(max = 120) String shopName) {
}

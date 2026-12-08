package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.SignupRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.UserResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.VendorProfileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Creates new accounts and reads the signed-in user.
 */
@Service
public class AuthService {

	private static final Logger log = LoggerFactory.getLogger(AuthService.class);

	private final AppUserRepository appUserRepository;
	private final VendorProfileRepository vendorProfileRepository;
	private final PasswordEncoder passwordEncoder;

	// Injects the repositories and the BCrypt encoder
	public AuthService(
			AppUserRepository appUserRepository,
			VendorProfileRepository vendorProfileRepository,
			PasswordEncoder passwordEncoder) {
		this.appUserRepository = appUserRepository;
		this.vendorProfileRepository = vendorProfileRepository;
		this.passwordEncoder = passwordEncoder;
	}

	// Creates a CUSTOMER or VENDOR account, and a PENDING shop for vendors, in one transaction
	@Transactional
	public UserResponse signup(SignupRequest request) {
		Role role = request.role() == null ? Role.CUSTOMER : request.role();
		if (role != Role.CUSTOMER && role != Role.VENDOR) {
			throw new InvalidSignupException("Only CUSTOMER or VENDOR accounts can sign up");
		}
		if (role == Role.VENDOR && (request.shopName() == null || request.shopName().isBlank())) {
			throw new InvalidSignupException("shopName is required for vendors");
		}

		String email = AppUser.normalizeEmail(request.email());
		if (appUserRepository.existsByEmail(email)) {
			throw new EmailAlreadyUsedException(email);
		}

		AppUser user = new AppUser(
				request.fullName().trim(),
				email,
				passwordEncoder.encode(request.password()),
				role,
				AuthProvider.LOCAL,
				true);

		try {
			user = appUserRepository.saveAndFlush(user);
		} catch (DataIntegrityViolationException ex) {
			throw new EmailAlreadyUsedException(email);
		}

		VendorStatus vendorStatus = null;
		if (role == Role.VENDOR) {
			VendorProfile profile = vendorProfileRepository.save(new VendorProfile(request.shopName().trim(), user));
			vendorStatus = profile.getStatus();
		}

		log.info("New {} account created with id {}", role, user.getId());
		return toResponse(user, vendorStatus);
	}

	// Returns the signed-in user with the vendor status when the user is a vendor
	@Transactional(readOnly = true)
	public UserResponse getCurrentUser(UUID userId) {
		AppUser user = appUserRepository.findById(userId)
				.orElseThrow(() -> new UserNotFoundException(userId));

		VendorStatus vendorStatus = null;
		if (user.getRole() == Role.VENDOR) {
			vendorStatus = vendorProfileRepository.findByUser_Id(userId)
					.map(VendorProfile::getStatus)
					.orElse(null);
		}
		return toResponse(user, vendorStatus);
	}

	// Maps the entity to the response DTO without the password hash
	private UserResponse toResponse(AppUser user, VendorStatus vendorStatus) {
		return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole(), vendorStatus);
	}

	/**
	 * Thrown when the email is already registered.
	 */
	public static class EmailAlreadyUsedException extends RuntimeException {

		// Creates the exception for the given email
		public EmailAlreadyUsedException(String email) {
			super("Email is already registered: " + email);
		}
	}

	/**
	 * Thrown when the sign-up asks for a role or data that is not allowed.
	 */
	public static class InvalidSignupException extends RuntimeException {

		// Creates the exception with a clear message
		public InvalidSignupException(String message) {
			super(message);
		}
	}

	/**
	 * Thrown when the signed-in user no longer exists.
	 */
	public static class UserNotFoundException extends RuntimeException {

		// Creates the exception for the given user id
		public UserNotFoundException(UUID userId) {
			super("User not found: " + userId);
		}
	}
}

package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.UserResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.VendorResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.VendorProfileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Admin actions: change a user's role and approve or block a vendor.
 */
@Service
public class AdminService {

	private static final Logger log = LoggerFactory.getLogger(AdminService.class);

	private final AppUserRepository appUserRepository;
	private final VendorProfileRepository vendorProfileRepository;

	// Injects the repositories
	public AdminService(AppUserRepository appUserRepository, VendorProfileRepository vendorProfileRepository) {
		this.appUserRepository = appUserRepository;
		this.vendorProfileRepository = vendorProfileRepository;
	}

	// Changes a user's role, an admin cannot change their own role so the store never loses its admin by mistake,
	// and a user can only become a VENDOR if they already have a vendor shop to approve
	@Transactional
	public UserResponse changeRole(UUID adminId, UUID userId, Role newRole) {
		if (userId.equals(adminId)) {
			throw new InvalidAdminActionException("You cannot change your own role");
		}
		AppUser user = appUserRepository.findById(userId)
				.orElseThrow(() -> new AuthService.UserNotFoundException(userId));

		VendorStatus vendorStatus = vendorProfileRepository.findByUser_Id(userId)
				.map(VendorProfile::getStatus)
				.orElse(null);
		if (newRole == Role.VENDOR && vendorStatus == null) {
			throw new InvalidAdminActionException("User has no vendor shop, so they cannot become a VENDOR. Sign up as a vendor with a shopName instead");
		}

		Role oldRole = user.getRole();
		user.setRole(newRole);
		log.info("Admin {} changed the role of user {} from {} to {}", adminId, userId, oldRole, newRole);

		return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole(),
				newRole == Role.VENDOR ? vendorStatus : null);
	}

	// Sets a vendor shop to PENDING, APPROVED or BLOCKED
	@Transactional
	public VendorResponse changeVendorStatus(UUID vendorId, VendorStatus newStatus) {
		VendorProfile profile = vendorProfileRepository.findById(vendorId)
				.orElseThrow(() -> new VendorNotFoundException(vendorId));

		VendorStatus oldStatus = profile.getStatus();
		profile.setStatus(newStatus);
		log.info("Vendor {} status changed from {} to {}", vendorId, oldStatus, newStatus);

		AppUser owner = profile.getUser();
		return new VendorResponse(profile.getId(), profile.getShopName(), profile.getStatus(),
				owner.getId(), owner.getEmail());
	}

	/**
	 * Thrown when no vendor profile has the given id.
	 */
	public static class VendorNotFoundException extends RuntimeException {

		// Creates the exception for the given vendor id
		public VendorNotFoundException(UUID vendorId) {
			super("Vendor not found: " + vendorId);
		}
	}

	/**
	 * Thrown when an admin action is not allowed.
	 */
	public static class InvalidAdminActionException extends RuntimeException {

		// Creates the exception with a clear message
		public InvalidAdminActionException(String message) {
			super(message);
		}
	}
}

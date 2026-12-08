package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.Entities.Product;
import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
import com.redstack_bazaar.Merge_and_Prey.repository.VendorProfileRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Checks used by the product endpoints (F4): only APPROVED vendors write catalog data,
 * and a vendor can only change their own products. Both checks throw AccessDeniedException, which gives 403.
 */
@Service
public class VendorAccessService {

	private final VendorProfileRepository vendorProfileRepository;

	// Injects the vendor profile repository
	public VendorAccessService(VendorProfileRepository vendorProfileRepository) {
		this.vendorProfileRepository = vendorProfileRepository;
	}

	// Returns the vendor's shop if it is APPROVED, otherwise denies access
	@Transactional(readOnly = true)
	public VendorProfile requireApprovedVendor(UUID userId) {
		VendorProfile profile = vendorProfileRepository.findByUser_Id(userId)
				.orElseThrow(() -> new AccessDeniedException("No vendor shop for this user"));
		if (profile.getStatus() != VendorStatus.APPROVED) {
			throw new AccessDeniedException("Vendor shop is " + profile.getStatus() + ", only APPROVED vendors can do this");
		}
		return profile;
	}

	// Denies access when the product belongs to another vendor
	public void requireOwner(Product product, UUID userId) {
		if (!isOwner(product, userId)) {
			throw new AccessDeniedException("This product belongs to another vendor");
		}
	}

	// Checks whether the product's shop belongs to the given user
	public boolean isOwner(Product product, UUID userId) {
		return product.getVendor() != null
				&& product.getVendor().getUser() != null
				&& product.getVendor().getUser().getId().equals(userId);
	}
}

package com.redstack_bazaar.Merge_and_Prey.DTO;

import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;

import java.util.UUID;

/**
 * A vendor shop as returned to the admin.
 */
public record VendorResponse(UUID id, String shopName, VendorStatus status, UUID userId, String email) {
}

package com.redstack_bazaar.Merge_and_Prey.DTO;

import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;

import java.util.UUID;

/**
 * The user returned by sign-up and GET /api/me. It never contains the password or its hash.
 * vendorStatus is only set for vendors.
 */
public record UserResponse(UUID id, String fullName, String email, Role role, VendorStatus vendorStatus) {
}

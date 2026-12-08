package com.redstack_bazaar.Merge_and_Prey.DTO;

import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Body for PATCH /api/admin/vendors/{id}/status.
 */
public record VendorStatusUpdateRequest(@NotNull VendorStatus status) {
}

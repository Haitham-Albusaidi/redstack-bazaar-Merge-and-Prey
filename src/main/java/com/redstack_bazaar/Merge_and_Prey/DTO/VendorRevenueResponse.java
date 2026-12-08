package com.redstack_bazaar.Merge_and_Prey.DTO;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Aggregated merchandise revenue for a single vendor.
 */
public record VendorRevenueResponse(UUID vendorId, String shopName, BigDecimal revenue) {
}

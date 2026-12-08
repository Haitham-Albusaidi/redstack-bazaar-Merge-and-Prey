package com.redstack_bazaar.Merge_and_Prey.DTO;

import com.redstack_bazaar.Merge_and_Prey.enums.Category;

import java.math.BigDecimal;

/**
 * Aggregated merchandise revenue for a single product category.
 */
public record CategoryRevenueResponse(Category category, BigDecimal revenue) {
}

package com.redstack_bazaar.Merge_and_Prey.DTO;

import com.redstack_bazaar.Merge_and_Prey.enums.Category;

import java.math.BigDecimal;
import java.util.UUID;

/** Public product representation returned by the catalog API. */
public record ProductResponse(
        UUID id,
        String name,
        String description,
        BigDecimal price,
        String currency,
        int stock,
        Category category,
        String size,
        Integer warrantyMonths,
        String material,
        Integer minAge,
        UUID sellerId
) {
}
package com.redstack_bazaar.Merge_and_Prey.DTO;

import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductRequest(
        @NotBlank @Size(max = 120)
        String name,

        @Size(max = 1000)
        String description,

        @NotNull @Positive @Digits(integer = 16, fraction = 3)
        BigDecimal price,

        // Integer lets validation reject an omitted value while accepting zero.
        @NotNull @PositiveOrZero
        Integer stock,

        @NotNull
        Category category,

        String size,
        Integer warrantyMonths,
        String material,
        Integer minAge,

        // Required for admin creates; vendor creates must not supply it.
        UUID sellerId
) {
}
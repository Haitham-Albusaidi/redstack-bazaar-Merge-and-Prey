package com.redstack_bazaar.Merge_and_Prey.DTO;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record PlaceOrderRequest(
		@NotEmpty List<@NotNull @Valid OrderItemRequest> items
) {
}

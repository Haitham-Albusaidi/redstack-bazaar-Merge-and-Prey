package com.redstack_bazaar.Merge_and_Prey.DTO;

import com.redstack_bazaar.Merge_and_Prey.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
		UUID id,
		OrderStatus status,
		LocalDateTime placedAt,
		BigDecimal total,
		List<OrderLineResponse> items
) {
}

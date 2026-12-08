package com.redstack_bazaar.Merge_and_Prey.DTO;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderLineResponse(
		UUID productId,
		String productName,
		int quantity,
		BigDecimal unitPrice,
		BigDecimal lineTotal
) {
}

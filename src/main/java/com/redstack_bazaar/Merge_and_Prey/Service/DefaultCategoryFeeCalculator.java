package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;

/**
 * Default category fee rules used until Issue #14 category rules are merged.
 */
@Component
public class DefaultCategoryFeeCalculator implements CategoryFeeCalculator {

	private static final Map<String, BigDecimal> CATEGORY_FEE_RATES = Map.of(
			"ELECTRONICS", new BigDecimal("0.020"),
			"FRAGILE", new BigDecimal("0.030"),
			"GROCERY", new BigDecimal("0.010"),
			"STANDARD", new BigDecimal("0.000")
	);

	// Calculates the fee for a line item using its category rate
	@Override
	public BigDecimal calculateLineFee(InvoiceLineItem lineItem) {
		String key = lineItem.category().trim().toUpperCase(Locale.ROOT);
		BigDecimal rate = CATEGORY_FEE_RATES.getOrDefault(key, BigDecimal.ZERO);
		return lineItem.lineTotal().multiply(rate);
	}
}

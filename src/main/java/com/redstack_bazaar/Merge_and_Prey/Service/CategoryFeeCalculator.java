package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceLineItem;

import java.math.BigDecimal;

/**
 * Strategy for calculating per-line category fees (integration point for #14).
 */
@FunctionalInterface
public interface CategoryFeeCalculator {

	// Calculates the category fee for a single order line
	BigDecimal calculateLineFee(InvoiceLineItem lineItem);
}

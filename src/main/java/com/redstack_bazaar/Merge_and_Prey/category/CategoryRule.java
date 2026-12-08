package com.redstack_bazaar.Merge_and_Prey.category;

import com.redstack_bazaar.Merge_and_Prey.Entities.Product;

import java.math.BigDecimal;

public interface CategoryRule {
     void validate (Product product);
     BigDecimal extraFee(BigDecimal lineSubtotal);
}

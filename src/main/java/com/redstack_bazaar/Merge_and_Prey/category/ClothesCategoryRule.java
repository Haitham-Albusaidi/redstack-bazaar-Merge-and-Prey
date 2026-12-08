package com.redstack_bazaar.Merge_and_Prey.category;

import com.redstack_bazaar.Merge_and_Prey.Entities.Product;

import java.math.BigDecimal;
import java.util.Set;

public class ClothesCategoryRule extends BaseCategoryRule{


    @Override
    protected void validateCategoryFields(Product product) {
        String siize = product.getSize();
        if(siize == null || siize.isBlank()){
            throw new CategoryValidationException("size", "size is required for clothes");
        }
        Set<String> allowedSizes = Set.of("XS", "S", "M", "L", "XL", "XXL");

        if (!allowedSizes.contains(siize)) {
            throw new CategoryValidationException("size", "size must be XS, S, M, L, XL, or XXL");
        }
    }

    @Override
    public BigDecimal extraFee(BigDecimal lineSubtotal) {
        return BigDecimal.ZERO;
    }
}

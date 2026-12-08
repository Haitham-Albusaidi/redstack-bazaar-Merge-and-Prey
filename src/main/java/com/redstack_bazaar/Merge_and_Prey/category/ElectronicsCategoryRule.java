package com.redstack_bazaar.Merge_and_Prey.category;

import com.redstack_bazaar.Merge_and_Prey.Entities.Product;

import java.math.BigDecimal;

public class ElectronicsCategoryRule extends BaseCategoryRule{
    @Override
    protected void validateCategoryFields(Product product) {
        Integer warr = product.getWarrantyMonths();
        if(warr==null||warr<1){
            throw new CategoryValidationException(
                    "warrantyMonths", "warrantyMonths is required and must be at least 1");
        }
    }

    @Override
    public BigDecimal extraFee(BigDecimal lineSubtotal) {
        return lineSubtotal.multiply(new BigDecimal("0.02"));
    }
}

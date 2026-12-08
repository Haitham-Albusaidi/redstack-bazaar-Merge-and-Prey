package com.redstack_bazaar.Merge_and_Prey.category;

import com.redstack_bazaar.Merge_and_Prey.Entities.Product;

import java.math.BigDecimal;

public class FurnitureCategoryRule extends BaseCategoryRule{
    @Override
    protected void validateCategoryFields(Product product) {
        String mat = product.getMaterial();
        if(mat == null ||mat.isBlank()){
            throw new CategoryValidationException("material", "material is required for furniture");
        }
    }

    @Override
    public BigDecimal extraFee(BigDecimal lineSubtotal) {
        return new BigDecimal("5");
    }
}

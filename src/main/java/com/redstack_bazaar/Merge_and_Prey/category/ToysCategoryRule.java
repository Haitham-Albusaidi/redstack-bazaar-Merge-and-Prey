package com.redstack_bazaar.Merge_and_Prey.category;

import com.redstack_bazaar.Merge_and_Prey.Entities.Product;

import java.math.BigDecimal;

public class ToysCategoryRule extends BaseCategoryRule{
    @Override
    protected void validateCategoryFields(Product product) {
        Integer age = product.getMinAge();
        if(age == null || (age<0 || age >18)){
            throw new CategoryValidationException(
                    "minAge", "minAge is required and must be between 0 and 18");
        }
    }

    @Override
    public BigDecimal extraFee(BigDecimal lineSubtotal) {
        return BigDecimal.ZERO;
    }
}

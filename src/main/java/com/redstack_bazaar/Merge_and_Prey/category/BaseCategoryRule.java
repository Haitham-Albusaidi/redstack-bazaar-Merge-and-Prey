package com.redstack_bazaar.Merge_and_Prey.category;

import com.redstack_bazaar.Merge_and_Prey.Entities.Product;

import java.math.BigDecimal;

public abstract class BaseCategoryRule implements CategoryRule {
    @Override
    public void validate(Product product) {
        BigDecimal price = product.getPrice();
        if (price == null || price.signum() <= 0) {
            throw new CategoryValidationException("price", "price must be greater than zero");
        }

        validateCategoryFields(product);
    }

    protected abstract void validateCategoryFields(Product product);
}

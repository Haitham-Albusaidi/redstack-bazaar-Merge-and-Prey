package com.redstack_bazaar.Merge_and_Prey.category;

import com.redstack_bazaar.Merge_and_Prey.Entities.Product;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class CategoryRuleTest {
    private final CategoryRuleRegistry rules = new CategoryRuleRegistry();

    private Product product(Category category) {
        return new Product("Test item", new BigDecimal("10.000"), 2, category, null);
    }

    @Test
    void clothesRequiresAnAllowedSize() {
        Product product = product(Category.CLOTHES);
        product.setSize("M");
        assertDoesNotThrow(() -> rules.getRule(Category.CLOTHES).validate(product));

        product.setSize(null);
        CategoryValidationException missing = assertThrows(CategoryValidationException.class,
                () -> rules.getRule(Category.CLOTHES).validate(product));
        assertEquals("size", missing.getField());

        product.setSize("XXXL");
        assertThrows(CategoryValidationException.class,
                () -> rules.getRule(Category.CLOTHES).validate(product));
    }

    @Test
    void electronicsRequiresWarrantyOfAtLeastOneMonth() {
        Product product = product(Category.ELECTRONICS);
        product.setWarrantyMonths(12);
        assertDoesNotThrow(() -> rules.getRule(Category.ELECTRONICS).validate(product));

        product.setWarrantyMonths(null);
        CategoryValidationException missing = assertThrows(CategoryValidationException.class,
                () -> rules.getRule(Category.ELECTRONICS).validate(product));
        assertEquals("warrantyMonths", missing.getField());

        product.setWarrantyMonths(0);
        assertThrows(CategoryValidationException.class,
                () -> rules.getRule(Category.ELECTRONICS).validate(product));
    }

    @Test
    void furnitureRequiresMaterial() {
        Product product = product(Category.FURNITURE);
        product.setMaterial("Oak");
        assertDoesNotThrow(() -> rules.getRule(Category.FURNITURE).validate(product));

        product.setMaterial(" ");
        CategoryValidationException missing = assertThrows(CategoryValidationException.class,
                () -> rules.getRule(Category.FURNITURE).validate(product));
        assertEquals("material", missing.getField());
    }

    @Test
    void toysRequireAgeBetweenZeroAndEighteen() {
        Product product = product(Category.TOYS);
        product.setMinAge(0);
        assertDoesNotThrow(() -> rules.getRule(Category.TOYS).validate(product));

        product.setMinAge(18);
        assertDoesNotThrow(() -> rules.getRule(Category.TOYS).validate(product));

        product.setMinAge(null);
        assertThrows(CategoryValidationException.class,
                () -> rules.getRule(Category.TOYS).validate(product));

        product.setMinAge(19);
        assertThrows(CategoryValidationException.class,
                () -> rules.getRule(Category.TOYS).validate(product));
    }

    @Test
    void everyRegisteredCategoryRuleRejectsNonpositivePrice() {
        for (Category category : Category.values()) {
            Product product = product(category);
            product.setPrice(BigDecimal.ZERO);
            assertThrows(CategoryValidationException.class,
                    () -> rules.getRule(category).validate(product), category.name());
        }
    }
}
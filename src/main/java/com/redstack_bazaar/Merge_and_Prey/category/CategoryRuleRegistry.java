package com.redstack_bazaar.Merge_and_Prey.category;

import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
@Component
public class CategoryRuleRegistry {
    private final Map<Category, CategoryRule> rules = new HashMap<>();

    public CategoryRuleRegistry() {
        rules.put(Category.CLOTHES, new ClothesCategoryRule());
        rules.put(Category.ELECTRONICS, new ElectronicsCategoryRule());
        rules.put(Category.FURNITURE, new FurnitureCategoryRule());
        rules.put(Category.TOYS, new ToysCategoryRule());
    }
    public CategoryRule getRule(Category category) {
        CategoryRule rule = rules.get(category);

        if (rule == null) {
            throw new CategoryValidationException(
                    "category", "category must be CLOTHES, ELECTRONICS, FURNITURE, or TOYS");
        }

        return rule;
    }
}

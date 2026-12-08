package com.redstack_bazaar.Merge_and_Prey.category;

public class CategoryValidationException extends IllegalArgumentException {
    private final String field;

    public CategoryValidationException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}

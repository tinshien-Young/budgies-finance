package com.budgies.finance.category.dto;

import com.budgies.finance.category.model.Category;
import com.budgies.finance.category.model.CategoryType;

import java.util.UUID;

public record CategoryResponse(
        UUID id,
        UUID parentCategoryId,
        String name,
        CategoryType type,
        boolean isDefault
) {

    public static CategoryResponse from(Category category) {
        Category parentCategory = category.getParentCategory();
        return new CategoryResponse(
                category.getId(),
                parentCategory == null ? null : parentCategory.getId(),
                category.getName(),
                category.getType(),
                category.isDefaultCategory()
        );
    }
}

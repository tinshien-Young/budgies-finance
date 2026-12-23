package com.budgies.finance.category.dto;

import com.budgies.finance.category.model.CategoryType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateCategoryRequest(
        @NotBlank(message = "Category name is required.")
        @Size(max = 100, message = "Category name must be at most 100 characters.")
        String name,
        @NotNull(message = "Category type is required.")
        CategoryType type,
        UUID parentCategoryId
) {
}

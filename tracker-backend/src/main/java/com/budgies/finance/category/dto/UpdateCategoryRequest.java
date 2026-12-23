package com.budgies.finance.category.dto;

import com.budgies.finance.category.model.CategoryType;
import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class UpdateCategoryRequest {

    @Size(max = 100, message = "Category name must be at most 100 characters.")
    private String name;

    private CategoryType type;
    private UUID parentCategoryId;
    private boolean parentCategoryIdProvided;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public CategoryType getType() {
        return type;
    }

    public void setType(CategoryType type) {
        this.type = type;
    }

    public UUID getParentCategoryId() {
        return parentCategoryId;
    }

    @JsonSetter("parentCategoryId")
    public void setParentCategoryId(UUID parentCategoryId) {
        this.parentCategoryId = parentCategoryId;
        parentCategoryIdProvided = true;
    }

    public boolean isParentCategoryIdProvided() {
        return parentCategoryIdProvided;
    }

    public boolean hasChanges() {
        return name != null || type != null || parentCategoryIdProvided;
    }
}

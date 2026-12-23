package com.budgies.finance.category.controller;

import com.budgies.finance.auth.service.SessionAuthentication;
import com.budgies.finance.category.dto.CategoryResponse;
import com.budgies.finance.category.dto.CreateCategoryRequest;
import com.budgies.finance.category.dto.UpdateCategoryRequest;
import com.budgies.finance.category.service.CategoryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;
    private final SessionAuthentication sessionAuthentication;

    public CategoryController(CategoryService categoryService, SessionAuthentication sessionAuthentication) {
        this.categoryService = categoryService;
        this.sessionAuthentication = sessionAuthentication;
    }

    @GetMapping
    public List<CategoryResponse> getCategories(HttpServletRequest servletRequest) {
        UUID userId = sessionAuthentication.requireUserId(servletRequest);
        return categoryService.getVisibleCategories(userId).stream()
                .map(CategoryResponse::from)
                .toList();
    }

    @GetMapping("/{categoryId}")
    public CategoryResponse getCategory(
            @PathVariable UUID categoryId,
            HttpServletRequest servletRequest
    ) {
        UUID userId = sessionAuthentication.requireUserId(servletRequest);
        return CategoryResponse.from(categoryService.getVisibleCategory(userId, categoryId));
    }

    @PostMapping
    public ResponseEntity<CategoryResponse> createCategory(
            @Valid @RequestBody CreateCategoryRequest request,
            HttpServletRequest servletRequest
    ) {
        UUID userId = sessionAuthentication.requireUserId(servletRequest);
        CategoryResponse response = CategoryResponse.from(categoryService.createCategory(userId, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/{categoryId}")
    public CategoryResponse updateCategory(
            @PathVariable UUID categoryId,
            @Valid @RequestBody UpdateCategoryRequest request,
            HttpServletRequest servletRequest
    ) {
        UUID userId = sessionAuthentication.requireUserId(servletRequest);
        return CategoryResponse.from(categoryService.updateCategory(userId, categoryId, request));
    }

    @DeleteMapping("/{categoryId}")
    public ResponseEntity<Void> deleteCategory(
            @PathVariable UUID categoryId,
            HttpServletRequest servletRequest
    ) {
        UUID userId = sessionAuthentication.requireUserId(servletRequest);
        categoryService.deleteCategory(userId, categoryId);
        return ResponseEntity.noContent().build();
    }
}

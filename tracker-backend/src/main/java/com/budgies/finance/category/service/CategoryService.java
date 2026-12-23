package com.budgies.finance.category.service;

import com.budgies.finance.api.ApiException;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.auth.repository.UserRepository;
import com.budgies.finance.category.dto.CreateCategoryRequest;
import com.budgies.finance.category.dto.UpdateCategoryRequest;
import com.budgies.finance.category.model.Category;
import com.budgies.finance.category.model.CategoryType;
import com.budgies.finance.category.repository.CategoryRepository;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final FinancialTransactionRepository transactionRepository;

    public CategoryService(
            CategoryRepository categoryRepository,
            UserRepository userRepository,
            FinancialTransactionRepository transactionRepository
    ) {
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
    }

    public List<Category> getVisibleCategories(UUID userId) {
        return categoryRepository.findByDefaultCategoryTrueOrUser_IdOrderByNameAsc(userId);
    }

    public Category getVisibleCategory(UUID userId, UUID categoryId) {
        return categoryRepository.findAvailableById(categoryId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Category was not found."));
    }

    @Transactional
    public Category createCategory(UUID userId, CreateCategoryRequest request) {
        User user = getUser(userId);
        Category parentCategory = resolveVisibleParent(userId, request.parentCategoryId());
        String name = normalizeName(request.name());
        ensureUniqueName(userId, name, null);
        Category category = new Category(user, parentCategory, name, request.type(), false);
        return saveCategory(category);
    }

    @Transactional
    public Category updateCategory(UUID userId, UUID categoryId, UpdateCategoryRequest request) {
        if (!request.hasChanges()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Provide a name, type, or parent category to update.");
        }

        Category category = getOwnedCustomCategory(userId, categoryId);
        String name = request.getName() == null ? category.getName() : normalizeName(request.getName());
        ensureUniqueName(userId, name, categoryId);
        CategoryType type = request.getType() == null ? category.getType() : request.getType();
        if (type != category.getType() && transactionRepository.existsByCategory_Id(categoryId)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Category type cannot be changed while the category is used by transactions."
            );
        }
        Category parentCategory = category.getParentCategory();

        if (request.isParentCategoryIdProvided()) {
            parentCategory = resolveVisibleParent(userId, request.getParentCategoryId());
            ensureNoHierarchyCycle(category, parentCategory);
        }

        category.update(name, type, parentCategory);
        return saveCategory(category);
    }

    @Transactional
    public void deleteCategory(UUID userId, UUID categoryId) {
        Category category = getOwnedCustomCategory(userId, categoryId);
        List<Category> children = categoryRepository.findByParentCategory_Id(category.getId());
        children.forEach(Category::clearParentCategory);
        categoryRepository.saveAllAndFlush(children);
        transactionRepository.clearCategory(category.getId());
        categoryRepository.delete(category);
        categoryRepository.flush();
    }

    @Transactional
    public void ensureDefaultCategories() {
        getOrCreateDefaultCategory("Food", null);
        getOrCreateDefaultCategory("Entertainment", null);
        Category bills = getOrCreateDefaultCategory("Bills", null);
        getOrCreateDefaultCategory("Rent", bills);
        getOrCreateDefaultCategory("Electricity", bills);
        getOrCreateDefaultCategory("Wifi", bills);
        getOrCreateDefaultCategory("Transport", null);
        getOrCreateDefaultCategory("Education", null);
        getOrCreateDefaultCategory("Shopping", null);
        getOrCreateDefaultCategory("Subscriptions", bills);
        getOrCreateDefaultCategory("Transfers Out", null);
        getOrCreateDefaultIncomeCategory("Transfers In");
        getOrCreateDefaultIncomeCategory("Refunds");
        getOrCreateDefaultIncomeCategory("Income");
    }

    private Category getOrCreateDefaultIncomeCategory(String name) {
        return categoryRepository.findByDefaultCategoryTrueAndNameAndParentCategoryIsNull(name)
                .orElseGet(() -> categoryRepository.save(new Category(null, null, name, CategoryType.income, true)));
    }

    private Category getOrCreateDefaultCategory(String name, Category parentCategory) {
        return (parentCategory == null
                ? categoryRepository.findByDefaultCategoryTrueAndNameAndParentCategoryIsNull(name)
                : categoryRepository.findByDefaultCategoryTrueAndNameAndParentCategory_Id(name, parentCategory.getId()))
                .orElseGet(() -> categoryRepository.save(new Category(null, parentCategory, name, CategoryType.expense, true)));
    }

    private Category getOwnedCustomCategory(UUID userId, UUID categoryId) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Category was not found."));

        if (category.isDefaultCategory()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Default categories cannot be changed or deleted.");
        }

        if (!category.isOwnedBy(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only change or delete your own categories.");
        }

        return category;
    }

    private User getUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required."));
    }

    private void ensureUniqueName(UUID userId, String name, UUID excludedCategoryId) {
        boolean duplicate = excludedCategoryId == null
                ? categoryRepository.existsByUser_IdAndNameIgnoreCase(userId, name)
                : categoryRepository.existsByUser_IdAndNameIgnoreCaseAndIdNot(userId, name, excludedCategoryId);
        if (duplicate) {
            throw duplicateNameException();
        }
    }

    private Category saveCategory(Category category) {
        try {
            return categoryRepository.saveAndFlush(category);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "A category with this name already exists.",
                    exception
            );
        }
    }

    private ApiException duplicateNameException() {
        return new ApiException(HttpStatus.CONFLICT, "A category with this name already exists.");
    }

    private Category resolveVisibleParent(UUID userId, UUID parentCategoryId) {
        if (parentCategoryId == null) {
            return null;
        }

        Category parentCategory = categoryRepository.findById(parentCategoryId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Parent category was not found."));

        if (!parentCategory.isDefaultCategory() && !parentCategory.isOwnedBy(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Parent category is not available to this user.");
        }

        return parentCategory;
    }

    private void ensureNoHierarchyCycle(Category category, Category parentCategory) {
        Set<UUID> visitedCategoryIds = new HashSet<>();
        Category currentCategory = parentCategory;

        while (currentCategory != null) {
            if (currentCategory.getId().equals(category.getId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "A category cannot be nested under itself or one of its descendants.");
            }
            if (!visitedCategoryIds.add(currentCategory.getId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Category hierarchy contains a cycle.");
            }
            currentCategory = currentCategory.getParentCategory();
        }
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Category name is required.");
        }
        return name.trim();
    }
}

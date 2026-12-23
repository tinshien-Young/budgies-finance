package com.budgies.finance.budget.service;

import com.budgies.finance.alert.service.AlertService;
import com.budgies.finance.api.ApiException;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.auth.repository.UserRepository;
import com.budgies.finance.budget.dto.BudgetLimitResponse;
import com.budgies.finance.budget.dto.BudgetResponse;
import com.budgies.finance.budget.dto.CreateBudgetRequest;
import com.budgies.finance.budget.dto.SetBudgetLimitRequest;
import com.budgies.finance.budget.dto.UpdateBudgetRequest;
import com.budgies.finance.budget.model.Budget;
import com.budgies.finance.budget.model.BudgetCategory;
import com.budgies.finance.budget.model.BudgetRuleType;
import com.budgies.finance.budget.repository.BudgetCategoryRepository;
import com.budgies.finance.budget.repository.BudgetRepository;
import com.budgies.finance.category.model.Category;
import com.budgies.finance.category.model.CategoryType;
import com.budgies.finance.category.service.CategoryService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final BudgetCategoryRepository budgetCategoryRepository;
    private final UserRepository userRepository;
    private final CategoryService categoryService;
    private final AlertService alertService;

    public BudgetService(
            BudgetRepository budgetRepository,
            BudgetCategoryRepository budgetCategoryRepository,
            UserRepository userRepository,
            CategoryService categoryService,
            AlertService alertService
    ) {
        this.budgetRepository = budgetRepository;
        this.budgetCategoryRepository = budgetCategoryRepository;
        this.userRepository = userRepository;
        this.categoryService = categoryService;
        this.alertService = alertService;
    }

    public List<BudgetResponse> list(UUID userId) {
        return budgetRepository.findAllByUser_IdOrderByStartDateDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    public BudgetResponse get(UUID userId, UUID budgetId) {
        return toResponse(getOwnedBudget(userId, budgetId));
    }

    @Transactional
    public BudgetResponse create(UUID userId, CreateBudgetRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required."));
        String name = request.name().trim();
        LocalDate endDate = switch (request.period()) {
            case weekly -> request.startDate().plusWeeks(1).minusDays(1);
            case monthly -> request.startDate().plusMonths(1).minusDays(1);
            case yearly -> request.startDate().plusYears(1).minusDays(1);
        };
        Budget budget = budgetRepository.saveAndFlush(
                new Budget(
                        user,
                        name,
                        request.totalAmount().setScale(2, RoundingMode.HALF_UP),
                        request.period(),
                        request.startDate(),
                        endDate
                )
        );
        return BudgetResponse.from(budget, List.of());
    }

    @Transactional
    public BudgetResponse updateTotalAmount(UUID userId, UUID budgetId, UpdateBudgetRequest request) {
        Budget budget = getOwnedBudget(userId, budgetId);
        budget.updateTotalAmount(request.totalAmount().setScale(2, RoundingMode.HALF_UP));
        return toResponse(budgetRepository.saveAndFlush(budget));
    }

    @Transactional
    public BudgetLimitResponse setLimit(
            UUID userId,
            UUID budgetId,
            UUID categoryId,
            SetBudgetLimitRequest request
    ) {
        Budget budget = getOwnedBudget(userId, budgetId);
        Category category = categoryService.getVisibleCategory(userId, categoryId);
        if (category.getType() != CategoryType.expense) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Spending limits require an expense category.");
        }

        BudgetRuleType ruleType = request.ruleType() == null ? BudgetRuleType.hard_limit : request.ruleType();
        BudgetCategory limit = budgetCategoryRepository.findByBudget_IdAndCategory_Id(budgetId, categoryId)
                .orElseGet(() -> new BudgetCategory(budget, category, request.limitAmount(), ruleType));
        limit.update(request.limitAmount().setScale(2, RoundingMode.HALF_UP), ruleType);
        limit = budgetCategoryRepository.saveAndFlush(limit);
        alertService.evaluateBudgetLimit(limit);
        return BudgetLimitResponse.from(limit);
    }

    private Budget getOwnedBudget(UUID userId, UUID budgetId) {
        return budgetRepository.findByIdAndUser_Id(budgetId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Budget was not found."));
    }

    private BudgetResponse toResponse(Budget budget) {
        List<BudgetLimitResponse> limits = budgetCategoryRepository
                .findAllByBudget_IdOrderByCategory_NameAsc(budget.getId()).stream()
                .map(BudgetLimitResponse::from)
                .toList();
        return BudgetResponse.from(budget, limits);
    }
}

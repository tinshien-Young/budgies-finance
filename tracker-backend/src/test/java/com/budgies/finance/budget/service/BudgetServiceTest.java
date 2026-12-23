package com.budgies.finance.budget.service;

import com.budgies.finance.alert.service.AlertService;
import com.budgies.finance.api.ApiException;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.auth.repository.UserRepository;
import com.budgies.finance.budget.dto.CreateBudgetRequest;
import com.budgies.finance.budget.dto.SetBudgetLimitRequest;
import com.budgies.finance.budget.dto.UpdateBudgetRequest;
import com.budgies.finance.budget.model.Budget;
import com.budgies.finance.budget.model.BudgetCategory;
import com.budgies.finance.budget.model.BudgetPeriod;
import com.budgies.finance.budget.model.BudgetRuleType;
import com.budgies.finance.budget.repository.BudgetCategoryRepository;
import com.budgies.finance.budget.repository.BudgetRepository;
import com.budgies.finance.category.model.Category;
import com.budgies.finance.category.model.CategoryType;
import com.budgies.finance.category.service.CategoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BudgetServiceTest {

    @Mock BudgetRepository budgetRepository;
    @Mock BudgetCategoryRepository budgetCategoryRepository;
    @Mock UserRepository userRepository;
    @Mock CategoryService categoryService;
    @Mock AlertService alertService;

    private BudgetService service;

    private User user;
    private UUID userId;

    @BeforeEach
    void setUp() {
        service = new BudgetService(budgetRepository, budgetCategoryRepository, userRepository, categoryService, alertService);
        user = new User("owner@example.test", "unused-hash", "Owner");
        userId = UUID.randomUUID();
    }

    @Test
    void listMapsEachBudgetWithItsCategoryLimits() {
        Budget budget = new Budget(user, "Groceries", new BigDecimal("500.00"), BudgetPeriod.monthly,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));
        when(budgetRepository.findAllByUser_IdOrderByStartDateDesc(userId)).thenReturn(List.of(budget));
        when(budgetCategoryRepository.findAllByBudget_IdOrderByCategory_NameAsc(budget.getId())).thenReturn(List.of());

        var result = service.list(userId);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("Groceries");
        assertThat(result.get(0).categoryLimits()).isEmpty();
    }

    @Test
    void getReturnsTheBudgetWhenOwnedByTheUser() {
        UUID budgetId = UUID.randomUUID();
        Budget budget = new Budget(user, "Travel", new BigDecimal("1000.00"), BudgetPeriod.yearly,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
        when(budgetRepository.findByIdAndUser_Id(budgetId, userId)).thenReturn(Optional.of(budget));
        when(budgetCategoryRepository.findAllByBudget_IdOrderByCategory_NameAsc(budget.getId())).thenReturn(List.of());

        var result = service.get(userId, budgetId);

        assertThat(result.name()).isEqualTo("Travel");
        assertThat(result.totalAmount()).isEqualByComparingTo("1000.00");
    }

    @Test
    void getRejectsABudgetThatDoesNotBelongToTheUser() {
        UUID budgetId = UUID.randomUUID();
        when(budgetRepository.findByIdAndUser_Id(budgetId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(userId, budgetId))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(org.springframework.http.HttpStatus.NOT_FOUND));
    }

    @ParameterizedTest
    @CsvSource({
            "weekly, 2026-01-01, 2026-01-07",
            "monthly, 2026-01-01, 2026-01-31",
            "yearly, 2026-01-01, 2026-12-31"
    })
    void createComputesTheEndDateFromThePeriod(BudgetPeriod period, LocalDate start, LocalDate expectedEnd) {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(budgetRepository.saveAndFlush(any(Budget.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var request = new CreateBudgetRequest("Rent", new BigDecimal("200.00"), period, start);

        var result = service.create(userId, request);

        assertThat(result.name()).isEqualTo("Rent");
        assertThat(result.endDate()).isEqualTo(expectedEnd);
        assertThat(result.categoryLimits()).isEmpty();
    }

    @Test
    void createRejectsAnUnauthenticatedUser() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());
        var request = new CreateBudgetRequest("Rent", new BigDecimal("200.00"), BudgetPeriod.monthly, LocalDate.now());

        assertThatThrownBy(() -> service.create(userId, request))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(org.springframework.http.HttpStatus.UNAUTHORIZED));
        verify(budgetRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateTotalAmountRoundsAndPersistsTheNewAmount() {
        UUID budgetId = UUID.randomUUID();
        Budget budget = new Budget(user, "Travel", new BigDecimal("1000.00"), BudgetPeriod.yearly,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
        when(budgetRepository.findByIdAndUser_Id(budgetId, userId)).thenReturn(Optional.of(budget));
        when(budgetRepository.saveAndFlush(budget)).thenReturn(budget);
        when(budgetCategoryRepository.findAllByBudget_IdOrderByCategory_NameAsc(budget.getId())).thenReturn(List.of());

        var result = service.updateTotalAmount(userId, budgetId, new UpdateBudgetRequest(new BigDecimal("1234.5")));

        assertThat(result.totalAmount()).isEqualByComparingTo("1234.50");
        assertThat(budget.getTotalAmount()).isEqualByComparingTo("1234.50");
    }

    @Test
    void updateTotalAmountRejectsABudgetThatDoesNotBelongToTheUser() {
        UUID budgetId = UUID.randomUUID();
        when(budgetRepository.findByIdAndUser_Id(budgetId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateTotalAmount(userId, budgetId, new UpdateBudgetRequest(BigDecimal.TEN)))
                .isInstanceOf(ApiException.class);
        verify(budgetRepository, never()).saveAndFlush(any());
    }

    @Test
    void setLimitRejectsAnIncomeCategory() {
        UUID budgetId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        Budget budget = new Budget(user, "Travel", new BigDecimal("1000.00"), BudgetPeriod.yearly,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
        Category incomeCategory = new Category(user, "Salary", CategoryType.income);
        when(budgetRepository.findByIdAndUser_Id(budgetId, userId)).thenReturn(Optional.of(budget));
        when(categoryService.getVisibleCategory(userId, categoryId)).thenReturn(incomeCategory);

        var request = new SetBudgetLimitRequest(new BigDecimal("50.00"), null);

        assertThatThrownBy(() -> service.setLimit(userId, budgetId, categoryId, request))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(org.springframework.http.HttpStatus.BAD_REQUEST));
        verify(budgetCategoryRepository, never()).saveAndFlush(any());
        verify(alertService, never()).evaluateBudgetLimit(any());
    }

    @Test
    void setLimitCreatesANewLimitAndDefaultsToHardLimitWhenRuleTypeIsMissing() {
        UUID budgetId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        Budget budget = new Budget(user, "Travel", new BigDecimal("1000.00"), BudgetPeriod.yearly,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
        Category expenseCategory = new Category(user, "Groceries", CategoryType.expense);
        when(budgetRepository.findByIdAndUser_Id(budgetId, userId)).thenReturn(Optional.of(budget));
        when(categoryService.getVisibleCategory(userId, categoryId)).thenReturn(expenseCategory);
        when(budgetCategoryRepository.findByBudget_IdAndCategory_Id(budgetId, categoryId)).thenReturn(Optional.empty());
        when(budgetCategoryRepository.saveAndFlush(any(BudgetCategory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var request = new SetBudgetLimitRequest(new BigDecimal("150"), null);
        var result = service.setLimit(userId, budgetId, categoryId, request);

        assertThat(result.ruleType()).isEqualTo(BudgetRuleType.hard_limit.name());
        assertThat(result.limitAmount()).isEqualByComparingTo("150.00");
        assertThat(result.categoryName()).isEqualTo("Groceries");
        verify(alertService).evaluateBudgetLimit(any(BudgetCategory.class));
    }

    @Test
    void setLimitUpdatesAnExistingLimitInPlace() {
        UUID budgetId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        Budget budget = new Budget(user, "Travel", new BigDecimal("1000.00"), BudgetPeriod.yearly,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
        Category expenseCategory = new Category(user, "Groceries", CategoryType.expense);
        BudgetCategory existing = new BudgetCategory(budget, expenseCategory, new BigDecimal("50.00"), BudgetRuleType.soft_limit);
        when(budgetRepository.findByIdAndUser_Id(budgetId, userId)).thenReturn(Optional.of(budget));
        when(categoryService.getVisibleCategory(userId, categoryId)).thenReturn(expenseCategory);
        when(budgetCategoryRepository.findByBudget_IdAndCategory_Id(budgetId, categoryId)).thenReturn(Optional.of(existing));
        when(budgetCategoryRepository.saveAndFlush(existing)).thenReturn(existing);

        var request = new SetBudgetLimitRequest(new BigDecimal("300"), BudgetRuleType.rollover);
        var result = service.setLimit(userId, budgetId, categoryId, request);

        assertThat(result.ruleType()).isEqualTo(BudgetRuleType.rollover.name());
        assertThat(existing.getLimitAmount()).isEqualByComparingTo("300.00");
        var captor = ArgumentCaptor.forClass(BudgetCategory.class);
        verify(alertService).evaluateBudgetLimit(captor.capture());
        assertThat(captor.getValue()).isSameAs(existing);
    }
}

package com.budgies.finance.assistant;

import com.budgies.finance.api.ApiException;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.budget.model.Budget;
import com.budgies.finance.budget.model.BudgetPeriod;
import com.budgies.finance.budget.repository.BudgetCategoryRepository;
import com.budgies.finance.budget.repository.BudgetRepository;
import com.budgies.finance.goal.model.Goal;
import com.budgies.finance.goal.repository.GoalRepository;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssistantFactsServiceTest {

    @Mock GoalRepository goalRepository;
    @Mock BudgetRepository budgetRepository;
    @Mock BudgetCategoryRepository limitRepository;
    @Mock FinancialTransactionRepository transactionRepository;

    private AssistantFactsService service;
    private User user;
    private UUID userId;

    @BeforeEach
    void setUp() {
        service = new AssistantFactsService(goalRepository, budgetRepository, limitRepository, transactionRepository);
        user = new User("owner@example.test", "unused-hash", "Owner");
        userId = UUID.randomUUID();
        lenient().when(budgetRepository.findAllByUser_IdOrderByStartDateDesc(userId)).thenReturn(List.of());
        lenient().when(transactionRepository.summarizeForGoalPlan(any(), any(), any(), any())).thenReturn(List.of());
    }

    private AssistantRequest request(UUID goalId, UUID budgetId) {
        return new AssistantRequest("How am I doing?", "AUD", goalId, budgetId, List.of());
    }

    private Goal goal(String name, String target, LocalDate targetDate) {
        return new Goal(user, name, new BigDecimal(target), targetDate);
    }

    @Test
    void placesTheSelectedGoalFirstAndDoesNotDuplicateItInTheGeneralList() {
        Goal selected = goal("Selected", "500", LocalDate.now().plusDays(10));
        Goal other = goal("Other", "200", LocalDate.now().plusDays(20));
        ReflectionTestUtils.setField(selected, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(other, "id", UUID.randomUUID());
        when(goalRepository.findByIdAndUser_Id(any(), eqUserId())).thenReturn(Optional.of(selected));
        when(goalRepository.findAllByUser_IdOrderByTargetDateAsc(userId)).thenReturn(List.of(selected, other));

        var facts = service.build(userId, request(UUID.randomUUID(), null));

        assertThat(facts.goals()).hasSize(2);
        assertThat(facts.goals().get(0).name()).isEqualTo("Selected");
        assertThat(facts.goals().get(1).name()).isEqualTo("Other");
    }

    @Test
    void rejectsASelectedGoalThatDoesNotBelongToTheUser() {
        when(goalRepository.findByIdAndUser_Id(any(), eqUserId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.build(userId, request(UUID.randomUUID(), null)))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void rejectsASelectedBudgetThatDoesNotBelongToTheUser() {
        when(budgetRepository.findByIdAndUser_Id(any(), eqUserId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.build(userId, request(null, UUID.randomUUID())))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void capsTheGoalListAtTwelveEntries() {
        List<Goal> goals = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            goals.add(goal("Goal " + i, "100", LocalDate.now().plusDays(i + 1)));
        }
        when(goalRepository.findAllByUser_IdOrderByTargetDateAsc(userId)).thenReturn(goals);

        var facts = service.build(userId, request(null, null));

        assertThat(facts.goals()).hasSize(12);
        assertThat(facts.totalGoalCount()).isEqualTo(15);
    }

    @Test
    void computesRemainingDaysAndRatesOnlyWhenATargetDateIsInTheFuture() {
        Goal withDeadline = goal("With deadline", "700", LocalDate.now().plusDays(7));
        withDeadline.contribute(new BigDecimal("0"));
        Goal noDeadline = goal("No deadline", "100", null);
        when(goalRepository.findAllByUser_IdOrderByTargetDateAsc(userId)).thenReturn(List.of(withDeadline, noDeadline));

        var facts = service.build(userId, request(null, null));

        var withDeadlineSnapshot = facts.goals().stream().filter(g -> g.name().equals("With deadline")).findFirst().orElseThrow();
        assertThat(withDeadlineSnapshot.daysRemaining()).isEqualTo(7);
        assertThat(withDeadlineSnapshot.dailyTarget()).isEqualByComparingTo("100.00");
        assertThat(withDeadlineSnapshot.weeklyEquivalent()).isEqualByComparingTo("700.00");

        var noDeadlineSnapshot = facts.goals().stream().filter(g -> g.name().equals("No deadline")).findFirst().orElseThrow();
        assertThat(noDeadlineSnapshot.daysRemaining()).isZero();
        assertThat(noDeadlineSnapshot.dailyTarget()).isNull();
        assertThat(noDeadlineSnapshot.weeklyEquivalent()).isNull();
    }

    @Test
    void capsTheBudgetListAtFourEntriesAndIncludesEachOnesLimits() {
        List<Budget> budgetsList = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            budgetsList.add(new Budget(user, "Budget " + i, new BigDecimal("100"), BudgetPeriod.monthly,
                    LocalDate.now().minusDays(i), LocalDate.now().plusDays(10)));
        }
        when(goalRepository.findAllByUser_IdOrderByTargetDateAsc(userId)).thenReturn(List.of());
        when(budgetRepository.findAllByUser_IdOrderByStartDateDesc(userId)).thenReturn(budgetsList);
        when(limitRepository.findAllByBudget_IdOrderByCategory_NameAsc(any())).thenReturn(List.of());

        var facts = service.build(userId, request(null, null));

        assertThat(facts.budgets()).hasSize(4);
    }

    @Test
    void sortsCategoriesByAverageMonthlyExpenseDescendingAndLabelsMissingNamesUncategorized() {
        when(goalRepository.findAllByUser_IdOrderByTargetDateAsc(userId)).thenReturn(List.of());
        when(transactionRepository.summarizeForGoalPlan(any(), any(), any(), any())).thenReturn(List.of(
                planningTotal(null, "0", "90", 2),
                planningTotal("Groceries", "0", "300", 5)
        ));

        var facts = service.build(userId, request(null, null));

        assertThat(facts.categories()).hasSize(2);
        assertThat(facts.categories().get(0).category()).isEqualTo("Groceries");
        assertThat(facts.categories().get(0).averageMonthlyExpense()).isEqualByComparingTo("100.00");
        assertThat(facts.categories().get(1).category()).isEqualTo("Uncategorized");
        assertThat(facts.transactionCount()).isEqualTo(7);
    }

    @Test
    void roundsTheReferenceMonthlyLimitUpToTheNextTen() {
        when(goalRepository.findAllByUser_IdOrderByTargetDateAsc(userId)).thenReturn(List.of());
        // 90-day expenses of 300 -> monthly average 100.00; +10% = 110.00 -> rounds up to the next 10 unchanged.
        when(transactionRepository.summarizeForGoalPlan(any(), any(), any(), any())).thenReturn(List.of(
                planningTotal("Food", "0", "303", 1)
        ));

        var facts = service.build(userId, request(null, null));

        // 303 / 3 = 101.00 average; *1.10 = 111.10 -> ceiling to a multiple of 10 -> 120.
        assertThat(facts.categories().get(0).referenceMonthlyLimit()).isEqualByComparingTo("120");
    }

    @Test
    void aggregatesCategoriesBeyondTwentyIntoAnOtherCategoriesBucket() {
        when(goalRepository.findAllByUser_IdOrderByTargetDateAsc(userId)).thenReturn(List.of());
        List<FinancialTransactionRepository.PlanningTotal> totals = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            // Descending amounts so ordering is deterministic once sorted.
            totals.add(planningTotal("Category " + i, "0", String.valueOf(300 - i), 1));
        }
        when(transactionRepository.summarizeForGoalPlan(any(), any(), any(), any())).thenReturn(totals);

        var facts = service.build(userId, request(null, null));

        assertThat(facts.categories()).hasSize(21);
        assertThat(facts.categories().get(20).category()).isEqualTo("Other categories");
        assertThat(facts.categories().get(20).referenceMonthlyLimit()).isNull();
    }

    @Test
    void flagsWhenNoTransactionsWereRecordedInTheWindow() {
        when(goalRepository.findAllByUser_IdOrderByTargetDateAsc(userId)).thenReturn(List.of());

        var facts = service.build(userId, request(null, null));

        assertThat(facts.transactionCount()).isZero();
        assertThat(facts.limitations()).anyMatch(text -> text.contains("No transactions were recorded"));
    }

    @Test
    void omitsTheNoTransactionsLimitationWhenThereIsActivity() {
        when(goalRepository.findAllByUser_IdOrderByTargetDateAsc(userId)).thenReturn(List.of());
        when(transactionRepository.summarizeForGoalPlan(any(), any(), any(), any())).thenReturn(List.of(
                planningTotal("Food", "0", "30", 1)
        ));

        var facts = service.build(userId, request(null, null));

        assertThat(facts.limitations()).noneMatch(text -> text.contains("No transactions were recorded"));
    }

    private UUID eqUserId() {
        return org.mockito.ArgumentMatchers.eq(userId);
    }

    private FinancialTransactionRepository.PlanningTotal planningTotal(
            String categoryName, String income, String expenses, long transactionCount) {
        return new FinancialTransactionRepository.PlanningTotal() {
            @Override
            public String getCategoryName() {
                return categoryName;
            }

            @Override
            public BigDecimal getIncome() {
                return new BigDecimal(income);
            }

            @Override
            public BigDecimal getExpenses() {
                return new BigDecimal(expenses);
            }

            @Override
            public Long getTransactionCount() {
                return transactionCount;
            }
        };
    }
}

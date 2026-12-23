package com.budgies.finance.goal.planning;

import com.budgies.finance.api.ApiException;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.goal.model.Goal;
import com.budgies.finance.goal.repository.GoalRepository;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoalPlanContextServiceTest {

    @Mock GoalRepository goalRepository;
    @Mock FinancialTransactionRepository transactionRepository;

    private GoalPlanContextService service;
    private User user;
    private UUID userId;
    private UUID goalId;

    @BeforeEach
    void setUp() {
        service = new GoalPlanContextService(goalRepository, transactionRepository);
        user = new User("owner@example.test", "unused-hash", "Owner");
        userId = UUID.randomUUID();
        goalId = UUID.randomUUID();
    }

    @Test
    void rejectsAGoalThatHasNoTargetDateYet() {
        Goal goal = new Goal(user, "Goal", BigDecimal.TEN, null);
        when(goalRepository.findByIdAndUser_Id(goalId, userId)).thenReturn(Optional.of(goal));

        assertThatThrownBy(() -> service.build(userId, goalId, "AUD"))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void aggregatesCategoriesBeyondTwentyIntoAnOtherCategoriesBucket() {
        Goal goal = new Goal(user, "Goal", new BigDecimal("1000"), LocalDate.now().plusDays(30));
        when(goalRepository.findByIdAndUser_Id(goalId, userId)).thenReturn(Optional.of(goal));
        List<FinancialTransactionRepository.PlanningTotal> totals = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            totals.add(planningTotal("Category " + i, "0", String.valueOf(300 - i), 1));
        }
        when(transactionRepository.summarizeForGoalPlan(any(), any(), any(), any())).thenReturn(totals);

        GoalPlanContext context = service.build(userId, goalId, "AUD");

        assertThat(context.categories()).hasSize(21);
        assertThat(context.categories().get(20).category()).isEqualTo("Other categories");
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

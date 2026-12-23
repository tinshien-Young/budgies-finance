package com.budgies.finance.goal.planning;

import com.budgies.finance.api.ApiException;
import com.budgies.finance.goal.model.GoalStatus;
import com.budgies.finance.goal.repository.GoalRepository;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class GoalPlanContextService {
    private final GoalRepository goals;
    private final FinancialTransactionRepository transactions;

    public GoalPlanContextService(GoalRepository goals, FinancialTransactionRepository transactions) {
        this.goals = goals;
        this.transactions = transactions;
    }

    @Transactional(readOnly = true)
    public GoalPlanContext build(UUID userId, UUID goalId, String currency) {
        var goal = goals.findByIdAndUser_Id(goalId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Goal was not found."));
        if (goal.getStatus() != GoalStatus.in_progress) {
            throw new ApiException(HttpStatus.CONFLICT, "Plans are available for goals in progress.");
        }
        if (goal.getTargetDate() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "This goal needs a target date before a plan can be generated.");
        }
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(89);
        var totals = transactions.summarizeForGoalPlan(userId, currency, start, today);
        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expenses = BigDecimal.ZERO;
        long count = 0;
        var categories = new ArrayList<GoalPlanContext.CategorySpending>();
        for (var total : totals) {
            income = income.add(total.getIncome());
            expenses = expenses.add(total.getExpenses());
            count += total.getTransactionCount();
            if (total.getExpenses().signum() > 0) {
                categories.add(new GoalPlanContext.CategorySpending(
                        total.getCategoryName() == null ? "Uncategorized" : total.getCategoryName(),
                        monthly(total.getExpenses())));
            }
        }
        categories.sort(Comparator.comparing(GoalPlanContext.CategorySpending::averageMonthlyAmount).reversed());
        // Bound the prompt while retaining the remaining spending as one aggregate.
        if (categories.size() > 20) {
            BigDecimal other = categories.subList(20, categories.size()).stream()
                    .map(GoalPlanContext.CategorySpending::averageMonthlyAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            categories = new ArrayList<>(categories.subList(0, 20));
            categories.add(new GoalPlanContext.CategorySpending("Other categories", other));
        }
        BigDecimal remaining = goal.getTargetAmount().subtract(goal.getCurrentAmount()).max(BigDecimal.ZERO);
        long days = ChronoUnit.DAYS.between(today, goal.getTargetDate());
        BigDecimal weekly = days > 0
                ? remaining.multiply(BigDecimal.valueOf(7)).divide(BigDecimal.valueOf(days), 2, RoundingMode.UP) : null;
        List<String> limitations = new ArrayList<>(List.of(
                "Goal amounts are assumed to use the selected currency; no currency conversion is performed.",
                "Monthly averages are 90-day recorded totals divided by three, including days with no records.",
                "Records may be incomplete and may include transfers. Income minus expenses is not verified disposable income.",
                "Other goals, debts, existing budget limits and future bills are not included in this plan."));
        if (count == 0) limitations.add("No transactions were recorded in this currency during the last 90 days.");
        if (days <= 0) limitations.add("The target date is today or in the past. Choose a new timeframe before relying on a weekly savings pace.");
        return new GoalPlanContext(currency, remaining, goal.getTargetDate(), days, weekly, start, today,
                count, monthly(income), monthly(expenses), List.copyOf(categories), List.copyOf(limitations));
    }

    private BigDecimal monthly(BigDecimal value) {
        return value.divide(BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);
    }
}

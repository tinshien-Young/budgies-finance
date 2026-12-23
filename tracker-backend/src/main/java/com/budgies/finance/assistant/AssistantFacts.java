package com.budgies.finance.assistant;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AssistantFacts(
        String currency, LocalDate asOfDate, LocalDate spendingStartDate, long transactionCount,
        BigDecimal averageMonthlyIncome, BigDecimal averageMonthlyExpenses,
        List<CategorySpending> categories, int totalGoalCount, List<GoalSnapshot> goals, List<BudgetSnapshot> budgets,
        List<String> limitations
) {
    public record CategorySpending(String category, BigDecimal averageMonthlyExpense,
                                   BigDecimal referenceMonthlyLimit) {}
    public record GoalSnapshot(String name, BigDecimal targetAmount, BigDecimal currentAmount,
                               BigDecimal remainingAmount, LocalDate targetDate, long daysRemaining,
                               BigDecimal dailyTarget, BigDecimal weeklyEquivalent, String status) {}
    public record BudgetSnapshot(String name, String period, LocalDate startDate, LocalDate endDate,
                                 BigDecimal totalAmount, List<LimitSnapshot> limits) {}
    public record LimitSnapshot(String category, BigDecimal limitAmount, BigDecimal spentThisPeriod) {}
}

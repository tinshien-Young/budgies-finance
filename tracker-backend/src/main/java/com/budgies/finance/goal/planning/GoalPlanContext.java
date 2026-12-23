package com.budgies.finance.goal.planning;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record GoalPlanContext(
        String currency, BigDecimal remainingAmount, LocalDate targetDate, long daysRemaining,
        BigDecimal weeklyTarget, LocalDate periodStart, LocalDate periodEnd,
        long transactionCount, BigDecimal averageMonthlyIncome, BigDecimal averageMonthlyExpenses,
        List<CategorySpending> categories, List<String> limitations
) {
    public record CategorySpending(String category, BigDecimal averageMonthlyAmount) {}
}

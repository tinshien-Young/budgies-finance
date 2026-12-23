package com.budgies.finance.budget.dto;

import com.budgies.finance.budget.model.Budget;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record BudgetResponse(
        UUID id,
        String name,
        BigDecimal totalAmount,
        String period,
        LocalDate startDate,
        LocalDate endDate,
        List<BudgetLimitResponse> categoryLimits
) {
    public static BudgetResponse from(Budget budget, List<BudgetLimitResponse> limits) {
        return new BudgetResponse(
                budget.getId(), budget.getName(), budget.getTotalAmount(), budget.getPeriod().name(),
                budget.getStartDate(), budget.getEndDate(), limits
        );
    }
}

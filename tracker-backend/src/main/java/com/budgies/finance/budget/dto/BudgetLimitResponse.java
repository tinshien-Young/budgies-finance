package com.budgies.finance.budget.dto;

import com.budgies.finance.budget.model.BudgetCategory;

import java.math.BigDecimal;
import java.util.UUID;

public record BudgetLimitResponse(
        UUID id,
        UUID categoryId,
        String categoryName,
        BigDecimal limitAmount,
        String ruleType
) {
    public static BudgetLimitResponse from(BudgetCategory limit) {
        return new BudgetLimitResponse(
                limit.getId(),
                limit.getCategory().getId(),
                limit.getCategory().getName(),
                limit.getLimitAmount(),
                limit.getRuleType().name()
        );
    }
}

package com.budgies.finance.budget.dto;

import com.budgies.finance.budget.model.BudgetRuleType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record SetBudgetLimitRequest(
        @NotNull(message = "Spending limit is required.")
        @DecimalMin(value = "0.01", message = "Spending limit must be greater than zero.")
        @Digits(integer = 12, fraction = 2, message = "Spending limit is too large.")
        BigDecimal limitAmount,
        BudgetRuleType ruleType
) {
}

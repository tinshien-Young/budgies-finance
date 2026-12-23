package com.budgies.finance.budget.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record UpdateBudgetRequest(
        @NotNull(message = "Total budget amount is required.")
        @DecimalMin(value = "0.01", message = "Total budget amount must be greater than zero.")
        @Digits(integer = 12, fraction = 2, message = "Total budget amount is too large.")
        BigDecimal totalAmount
) {
}

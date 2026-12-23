package com.budgies.finance.budget.dto;

import com.budgies.finance.budget.model.BudgetPeriod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateBudgetRequest(
        @NotBlank(message = "Budget name is required.")
        @Size(max = 100, message = "Budget name must be at most 100 characters.")
        String name,
        @NotNull(message = "Total budget amount is required.")
        @DecimalMin(value = "0.01", message = "Total budget amount must be greater than zero.")
        @Digits(integer = 12, fraction = 2, message = "Total budget amount is too large.")
        BigDecimal totalAmount,
        @NotNull(message = "Budget period is required.") BudgetPeriod period,
        @NotNull(message = "Budget start date is required.") LocalDate startDate
) {
}

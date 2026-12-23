package com.budgies.finance.goal.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record GoalContributionRequest(
        @NotNull(message = "Contribution amount is required.")
        @DecimalMin(value = "0.01", message = "Contribution amount must be greater than zero.")
        @Digits(integer = 12, fraction = 2, message = "Contribution amount is too large.")
        BigDecimal amount
) {
}

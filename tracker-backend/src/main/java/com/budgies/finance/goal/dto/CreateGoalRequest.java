package com.budgies.finance.goal.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateGoalRequest(
        @NotBlank(message = "Goal name is required.")
        @Size(max = 100, message = "Goal name must be at most 100 characters.")
        String name,
        @NotNull(message = "Target amount is required.")
        @DecimalMin(value = "0.01", message = "Target amount must be greater than zero.")
        @Digits(integer = 12, fraction = 2, message = "Target amount is too large.")
        BigDecimal targetAmount,
        @NotNull(message = "Target date is required.")
        @FutureOrPresent(message = "Target date cannot be in the past.")
        LocalDate targetDate
) {
}

package com.budgies.finance.goal.planning;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record GoalPlanRequest(
        @NotNull @Pattern(regexp = "[A-Z]{3}", message = "Choose a three-letter currency code.") String currency,
        @Size(max = 500, message = "Preferences must be at most 500 characters.") String preferences
) {}

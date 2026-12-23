package com.budgies.finance.budget.model;

import com.fasterxml.jackson.annotation.JsonCreator;

import java.util.Locale;

public enum BudgetPeriod {
    weekly,
    monthly,
    yearly;

    @JsonCreator
    public static BudgetPeriod fromValue(String value) {
        return value == null ? null : valueOf(value.trim().toLowerCase(Locale.ROOT));
    }
}

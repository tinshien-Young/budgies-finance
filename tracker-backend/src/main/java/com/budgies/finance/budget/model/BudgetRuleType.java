package com.budgies.finance.budget.model;

import com.fasterxml.jackson.annotation.JsonCreator;

import java.util.Locale;

public enum BudgetRuleType {
    hard_limit,
    soft_limit,
    rollover;

    @JsonCreator
    public static BudgetRuleType fromValue(String value) {
        return value == null ? null : valueOf(value.trim().toLowerCase(Locale.ROOT));
    }
}

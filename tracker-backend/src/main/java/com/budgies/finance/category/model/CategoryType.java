package com.budgies.finance.category.model;

import com.fasterxml.jackson.annotation.JsonCreator;

import java.util.Locale;

public enum CategoryType {
    income,
    expense;

    @JsonCreator
    public static CategoryType fromValue(String value) {
        if (value == null) {
            return null;
        }

        return CategoryType.valueOf(value.trim().toLowerCase(Locale.ROOT));
    }

    public String getDatabaseValue() {
        return name();
    }
}

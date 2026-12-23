package com.budgies.finance.account.model;

public enum AccountType {
    BANK("bank"),
    CSV_IMPORT("csv_import"),
    MANUAL("manual");

    private final String databaseValue;

    AccountType(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    public String getDatabaseValue() {
        return databaseValue;
    }

    public static AccountType fromDatabaseValue(String value) {
        for (AccountType type : values()) {
            if (type.databaseValue.equals(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown account type: " + value);
    }
}

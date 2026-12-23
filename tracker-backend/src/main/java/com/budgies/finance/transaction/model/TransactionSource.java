package com.budgies.finance.transaction.model;

public enum TransactionSource {
    MANUAL("manual"),
    IMPORT("import"),
    API("api");

    private final String databaseValue;

    TransactionSource(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    public String getDatabaseValue() {
        return databaseValue;
    }

    public static TransactionSource fromDatabaseValue(String value) {
        for (TransactionSource source : values()) {
            if (source.databaseValue.equals(value)) {
                return source;
            }
        }
        throw new IllegalArgumentException("Unknown transaction source: " + value);
    }
}

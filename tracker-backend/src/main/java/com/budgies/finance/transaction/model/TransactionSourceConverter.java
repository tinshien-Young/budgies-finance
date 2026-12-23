package com.budgies.finance.transaction.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class TransactionSourceConverter implements AttributeConverter<TransactionSource, String> {

    @Override
    public String convertToDatabaseColumn(TransactionSource attribute) {
        return attribute == null ? null : attribute.getDatabaseValue();
    }

    @Override
    public TransactionSource convertToEntityAttribute(String databaseValue) {
        return databaseValue == null ? null : TransactionSource.fromDatabaseValue(databaseValue);
    }
}

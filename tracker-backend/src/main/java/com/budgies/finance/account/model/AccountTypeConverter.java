package com.budgies.finance.account.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class AccountTypeConverter implements AttributeConverter<AccountType, String> {

    @Override
    public String convertToDatabaseColumn(AccountType attribute) {
        return attribute == null ? null : attribute.getDatabaseValue();
    }

    @Override
    public AccountType convertToEntityAttribute(String databaseValue) {
        return databaseValue == null ? null : AccountType.fromDatabaseValue(databaseValue);
    }
}

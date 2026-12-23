package com.budgies.finance.account.dto;

import com.budgies.finance.account.model.Account;

import java.math.BigDecimal;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        String name,
        String type,
        BigDecimal balance,
        String currency,
        String institutionName
) {
    public static AccountResponse from(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getName(),
                account.getType().getDatabaseValue(),
                account.getBalance(),
                account.getCurrency(),
                account.getInstitutionName()
        );
    }
}

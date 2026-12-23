package com.budgies.finance.banking.provider;

import java.math.BigDecimal;

public record BankProviderAccount(
        String externalId,
        String name,
        String institutionId,
        BigDecimal balance,
        String currency
) {
}

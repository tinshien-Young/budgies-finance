package com.budgies.finance.banking.provider;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BankProviderTransaction(
        String externalId,
        String externalAccountId,
        BigDecimal amount,
        String description,
        LocalDate transactionDate,
        String status,
        String transactionClass,
        String categoryName,
        String categoryGroup
) {
}

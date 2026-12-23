package com.budgies.finance.banking.provider;

import com.budgies.finance.banking.model.BankConnectionStatus;

import java.util.List;

public record BankSnapshot(
        BankConnectionStatus status,
        List<BankProviderAccount> accounts,
        List<BankProviderTransaction> transactions,
        int ignoredRecords
) {
}

package com.budgies.finance.banking.dto;

import java.time.Instant;
import java.util.UUID;

public record BankSyncResponse(
        UUID connectionId,
        String status,
        int accountCount,
        int createdAccounts,
        int createdTransactions,
        int updatedTransactions,
        int removedPendingTransactions,
        int ignoredRecords,
        Instant syncedAt
) {
}

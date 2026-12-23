package com.budgies.finance.transaction.dto;

import java.util.UUID;

public record ImportTransactionsResponse(int importedCount, UUID accountId, String accountName) {
}

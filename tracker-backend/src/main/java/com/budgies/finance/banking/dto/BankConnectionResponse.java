package com.budgies.finance.banking.dto;

import com.budgies.finance.banking.model.BankConnection;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

public record BankConnectionResponse(
        UUID id,
        String provider,
        String status,
        Instant lastSyncedAt,
        long accountCount
) {
    public static BankConnectionResponse from(BankConnection connection, long accountCount) {
        return new BankConnectionResponse(
                connection.getId(),
                connection.getProvider(),
                connection.getStatus().name().toLowerCase(Locale.ROOT).replace('_', '-'),
                connection.getLastSyncedAt(),
                accountCount
        );
    }
}

package com.budgies.finance.banking.dto;

import java.time.Instant;
import java.util.UUID;

public record BankAuthLinkResponse(
        UUID connectionId,
        String provider,
        String url,
        Instant expiresAt
) {
}

package com.budgies.finance.banking.provider;

import java.time.Instant;

public record BankAuthLink(String url, Instant expiresAt) {
}

package com.budgies.finance.account.dto;

import jakarta.validation.constraints.Size;

public record UpdateAccountRequest(
        @Size(max = 100, message = "Account name must be at most 100 characters.")
        String name,
        String currency
) {
    public boolean hasChanges() {
        return name != null || currency != null;
    }
}

package com.budgies.finance.account.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateAccountRequest(
        @NotBlank(message = "Account name is required.")
        @Size(max = 100, message = "Account name must be at most 100 characters.")
        String name,
        String currency
) {
}

package com.budgies.finance.auth.dto;

import com.budgies.finance.auth.PasswordPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeleteAccountRequest(
        @NotBlank(message = "Current password is required.")
        @Size(max = PasswordPolicy.MAX_LENGTH, message = "Current password must be at most 128 characters.")
        String currentPassword
) {
}

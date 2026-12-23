package com.budgies.finance.transaction.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreateTransactionRequest(
        @NotNull(message = "Amount is required.") BigDecimal amount,
        @NotBlank(message = "Description is required.") @Size(max = 2000, message = "Description is too long.") String description,
        @NotNull(message = "Transaction date is required.") LocalDate transactionDate,
        UUID categoryId,
        @NotBlank(message = "Account name is required.") @Size(max = 100, message = "Account name is too long.") String accountName,
        @Pattern(regexp = "(?i)^[A-Z]{3}$", message = "Currency must be a three-letter code.") String currency
) {
}

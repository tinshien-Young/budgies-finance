package com.budgies.finance.transaction.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class UpdateTransactionRequest {

    private BigDecimal amount;

    @Size(max = 2000, message = "Description is too long.")
    private String description;

    private LocalDate transactionDate;
    private UUID categoryId;
    private boolean categoryIdProvided;
    private UUID accountId;

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDate getTransactionDate() {
        return transactionDate;
    }

    public void setTransactionDate(LocalDate transactionDate) {
        this.transactionDate = transactionDate;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    @JsonSetter("categoryId")
    public void setCategoryId(UUID categoryId) {
        this.categoryId = categoryId;
        categoryIdProvided = true;
    }

    public boolean isCategoryIdProvided() {
        return categoryIdProvided;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public void setAccountId(UUID accountId) {
        this.accountId = accountId;
    }

    public boolean hasChanges() {
        return amount != null
                || description != null
                || transactionDate != null
                || categoryIdProvided
                || accountId != null;
    }
}

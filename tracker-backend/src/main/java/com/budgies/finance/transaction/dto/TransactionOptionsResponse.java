package com.budgies.finance.transaction.dto;

import com.budgies.finance.account.model.Account;
import com.budgies.finance.category.model.Category;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record TransactionOptionsResponse(
        List<AccountOption> accounts,
        List<CategoryOption> categories
) {
    public record AccountOption(UUID id, String name, String type, BigDecimal balance, String currency) {
        public static AccountOption from(Account account) {
            return new AccountOption(
                    account.getId(), account.getName(), account.getType().getDatabaseValue(), account.getBalance(), account.getCurrency()
            );
        }
    }

    public record CategoryOption(UUID id, String name, String type, boolean isDefault) {
        public static CategoryOption from(Category category) {
            return new CategoryOption(
                    category.getId(), category.getName(), category.getType().getDatabaseValue(), category.isDefaultCategory()
            );
        }
    }
}

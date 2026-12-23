package com.budgies.finance.account.service;

import com.budgies.finance.account.dto.CreateAccountRequest;
import com.budgies.finance.account.dto.UpdateAccountRequest;
import com.budgies.finance.account.model.Account;
import com.budgies.finance.account.model.AccountType;
import com.budgies.finance.account.repository.AccountRepository;
import com.budgies.finance.api.ApiException;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.auth.repository.UserRepository;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class AccountService {

    private static final String DEFAULT_CURRENCY = "AUD";

    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final FinancialTransactionRepository transactionRepository;

    public AccountService(
            AccountRepository accountRepository,
            UserRepository userRepository,
            FinancialTransactionRepository transactionRepository
    ) {
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
    }

    public List<Account> getAccounts(UUID userId) {
        return accountRepository.findAllByUser_IdOrderByNameAsc(userId);
    }

    public Account getAccount(UUID userId, UUID accountId) {
        return getOwnedAccount(userId, accountId);
    }

    @Transactional
    public Account createAccount(UUID userId, CreateAccountRequest request) {
        User user = getUser(userId);
        String name = normalizeName(request.name());
        ensureUniqueName(userId, name, null);
        return saveAccount(new Account(user, name, AccountType.MANUAL, normalizeCurrencyOrDefault(request.currency())));
    }

    @Transactional
    public Account updateAccount(UUID userId, UUID accountId, UpdateAccountRequest request) {
        if (!request.hasChanges()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Provide a name or currency to update.");
        }

        Account account = getOwnedAccount(userId, accountId);
        String name = request.name() == null ? account.getName() : normalizeName(request.name());
        String currency = request.currency() == null ? account.getCurrency() : normalizeCurrency(request.currency());
        if (account.getType() == AccountType.BANK
                && request.currency() != null
                && !currency.equals(account.getCurrency())) {
            throw new ApiException(HttpStatus.CONFLICT, "Bank account currency is controlled by bank sync.");
        }
        ensureUniqueName(userId, name, accountId);
        account.updateDetails(name, currency);
        return saveAccount(account);
    }

    @Transactional
    public void deleteAccount(UUID userId, UUID accountId) {
        Account account = getOwnedAccount(userId, accountId);
        if (account.getType() == AccountType.BANK) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Disconnect the bank connection to remove imported bank accounts."
            );
        }
        transactionRepository.deleteAllByAccountId(accountId);
        accountRepository.delete(account);
        accountRepository.flush();
    }

    @Transactional
    public Account getOrCreateForTransaction(
            UUID userId,
            String rawName,
            AccountType type,
            String rawCurrency
    ) {
        String name = normalizeName(rawName);
        Account existing = accountRepository.findFirstByUser_IdAndNameIgnoreCaseOrderById(userId, name)
                .orElse(null);
        if (existing != null) {
            if (existing.getType() == AccountType.BANK && type != AccountType.BANK) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "Bank account balances are controlled by bank sync. Use a different account name."
                );
            }
            return existing;
        }
        User user = getUser(userId);
        return saveAccount(new Account(
                user,
                name,
                type,
                normalizeCurrencyOrDefault(rawCurrency)
        ));
    }

    private Account getOwnedAccount(UUID userId, UUID accountId) {
        return accountRepository.findByIdAndUser_Id(accountId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Account was not found."));
    }

    private User getUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required."));
    }

    private void ensureUniqueName(UUID userId, String name, UUID excludedAccountId) {
        boolean duplicate = excludedAccountId == null
                ? accountRepository.existsByUser_IdAndNameIgnoreCase(userId, name)
                : accountRepository.existsByUser_IdAndNameIgnoreCaseAndIdNot(userId, name, excludedAccountId);
        if (duplicate) {
            throw duplicateNameException();
        }
    }

    private Account saveAccount(Account account) {
        try {
            return accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "An account with this name already exists.",
                    exception
            );
        }
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Account name is required.");
        }
        String normalized = name.trim();
        if (normalized.length() > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Account name must be at most 100 characters.");
        }
        return normalized;
    }

    private String normalizeCurrencyOrDefault(String currency) {
        return currency == null || currency.isBlank() ? DEFAULT_CURRENCY : normalizeCurrency(currency);
    }

    private String normalizeCurrency(String currency) {
        String normalized = currency.trim().toUpperCase(Locale.ROOT);
        if (!normalized.matches("[A-Z]{3}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Currency must be a three-letter code.");
        }
        return normalized;
    }

    private ApiException duplicateNameException() {
        return new ApiException(HttpStatus.CONFLICT, "An account with this name already exists.");
    }
}

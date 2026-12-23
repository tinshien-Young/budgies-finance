package com.budgies.finance.banking.service;

import com.budgies.finance.account.model.Account;
import com.budgies.finance.account.repository.AccountRepository;
import com.budgies.finance.api.ApiException;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.auth.repository.UserRepository;
import com.budgies.finance.banking.model.BankConnection;
import com.budgies.finance.banking.provider.BankProviderAccount;
import com.budgies.finance.banking.provider.BankProviderTransaction;
import com.budgies.finance.banking.provider.BankSnapshot;
import com.budgies.finance.banking.repository.BankConnectionRepository;
import com.budgies.finance.category.model.Category;
import com.budgies.finance.category.service.CategoryMappingService;
import com.budgies.finance.transaction.model.FinancialTransaction;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class BankImportService {

    private final BankConnectionRepository connectionRepository;
    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final FinancialTransactionRepository transactionRepository;
    private final CategoryMappingService categoryMappingService;

    public BankImportService(
            BankConnectionRepository connectionRepository,
            UserRepository userRepository,
            AccountRepository accountRepository,
            FinancialTransactionRepository transactionRepository,
            CategoryMappingService categoryMappingService
    ) {
        this.connectionRepository = connectionRepository;
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.categoryMappingService = categoryMappingService;
    }

    @Transactional
    public ImportResult importSnapshot(
            UUID userId,
            UUID connectionId,
            String provider,
            BankSnapshot snapshot
    ) {
        BankConnection connection = connectionRepository.findForUpdate(connectionId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Bank connection was not found."));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required."));

        List<Account> allAccounts = accountRepository.findAllByUser_IdOrderByNameAsc(userId);
        List<Account> providerAccounts = accountRepository.findAllByUser_IdAndExternalProvider(userId, provider);
        Map<String, Account> accountsByExternalId = new HashMap<>();
        providerAccounts.forEach(account -> accountsByExternalId.put(account.getExternalAccountId(), account));
        Set<String> occupiedNames = new HashSet<>();
        allAccounts.forEach(account -> occupiedNames.add(account.getName().toLowerCase(Locale.ROOT)));

        List<Account> accountsToSave = new ArrayList<>();
        int createdAccounts = 0;
        for (BankProviderAccount providerAccount : snapshot.accounts()) {
            Account account = accountsByExternalId.get(providerAccount.externalId());
            if (account == null) {
                String uniqueName = uniqueAccountName(providerAccount.name(), occupiedNames);
                account = Account.bankAccount(
                        user,
                        uniqueName,
                        providerAccount.institutionId(),
                        provider,
                        providerAccount.externalId(),
                        providerAccount.balance() == null
                                ? java.math.BigDecimal.ZERO.setScale(2)
                                : providerAccount.balance(),
                        providerAccount.currency()
                );
                accountsByExternalId.put(providerAccount.externalId(), account);
                occupiedNames.add(uniqueName.toLowerCase(Locale.ROOT));
                createdAccounts++;
            } else {
                account.syncBankDetails(
                        providerAccount.institutionId(),
                        providerAccount.balance(),
                        providerAccount.currency()
                );
            }
            accountsToSave.add(account);
        }
        accountRepository.saveAllAndFlush(accountsToSave);

        Map<TransactionKey, FinancialTransaction> existingByKey = new HashMap<>();
        List<FinancialTransaction> existingTransactions = transactionRepository
                .findAllByAccountUserIdAndExternalProvider(userId, provider);
        for (FinancialTransaction transaction : existingTransactions) {
            if (transaction.getExternalTransactionId() != null
                    && transaction.getAccount().getExternalAccountId() != null) {
                existingByKey.put(
                        new TransactionKey(
                                transaction.getAccount().getExternalAccountId(),
                                transaction.getExternalTransactionId()
                        ),
                        transaction
                );
            }
        }

        List<FinancialTransaction> transactionsToSave = new ArrayList<>();
        Set<TransactionKey> seenKeys = new HashSet<>();
        CategoryMappingService.MappingSession categoryMapping = categoryMappingService.begin();
        int createdTransactions = 0;
        int updatedTransactions = 0;
        int ignoredRecords = snapshot.ignoredRecords();

        for (BankProviderTransaction providerTransaction : snapshot.transactions()) {
            Account account = accountsByExternalId.get(providerTransaction.externalAccountId());
            if (account == null) {
                ignoredRecords++;
                continue;
            }
            TransactionKey key = new TransactionKey(
                    providerTransaction.externalAccountId(),
                    providerTransaction.externalId()
            );
            seenKeys.add(key);
            FinancialTransaction transaction = existingByKey.get(key);
            boolean categoryNeedsMapping = transaction == null
                    || transaction.getCategory() == null
                    || transaction.getAmount().signum() != providerTransaction.amount().signum();
            Category mappedCategory = categoryNeedsMapping
                    ? categoryMapping.resolveProviderCategory(
                            providerTransaction.amount(),
                            providerTransaction.transactionClass(),
                            providerTransaction.categoryName(),
                            providerTransaction.categoryGroup()
                    )
                    : null;
            if (transaction == null) {
                transaction = FinancialTransaction.apiTransaction(
                        account,
                        mappedCategory,
                        providerTransaction.amount(),
                        providerTransaction.description(),
                        providerTransaction.transactionDate(),
                        provider,
                        providerTransaction.externalId(),
                        providerTransaction.status()
                );
                createdTransactions++;
            } else {
                transaction.syncApiDetails(
                        account,
                        providerTransaction.amount(),
                        providerTransaction.description(),
                        providerTransaction.transactionDate(),
                        providerTransaction.status()
                );
                transaction.assignCategoryIfMissing(mappedCategory);
                updatedTransactions++;
            }
            transactionsToSave.add(transaction);
        }

        List<FinancialTransaction> stalePending = existingTransactions.stream()
                .filter(transaction -> "pending".equals(transaction.getExternalStatus()))
                .filter(transaction -> !seenKeys.contains(new TransactionKey(
                        transaction.getAccount().getExternalAccountId(),
                        transaction.getExternalTransactionId()
                )))
                .toList();
        transactionRepository.deleteAll(stalePending);
        transactionRepository.saveAll(transactionsToSave);
        transactionRepository.flush();

        Instant syncedAt = Instant.now();
        connection.markSynced(snapshot.status(), syncedAt);
        connectionRepository.saveAndFlush(connection);

        return new ImportResult(
                snapshot.accounts().size(),
                createdAccounts,
                createdTransactions,
                updatedTransactions,
                stalePending.size(),
                ignoredRecords,
                syncedAt
        );
    }

    private String uniqueAccountName(String requestedName, Set<String> occupiedNames) {
        String base = requestedName == null || requestedName.isBlank() ? "Bank account" : requestedName.trim();
        if (base.length() > 100) {
            base = base.substring(0, 100).trim();
        }
        if (!occupiedNames.contains(base.toLowerCase(Locale.ROOT))) {
            return base;
        }
        for (int suffix = 2; suffix < 10_000; suffix++) {
            String marker = " (" + suffix + ")";
            String candidate = base.substring(0, Math.min(base.length(), 100 - marker.length())).trim() + marker;
            if (!occupiedNames.contains(candidate.toLowerCase(Locale.ROOT))) {
                return candidate;
            }
        }
        throw new ApiException(HttpStatus.CONFLICT, "Could not create a unique name for the imported bank account.");
    }

    private record TransactionKey(String accountId, String transactionId) {
    }

    public record ImportResult(
            int accountCount,
            int createdAccounts,
            int createdTransactions,
            int updatedTransactions,
            int removedPendingTransactions,
            int ignoredRecords,
            Instant syncedAt
    ) {
    }
}

package com.budgies.finance.banking.service;

import com.budgies.finance.account.model.Account;
import com.budgies.finance.account.repository.AccountRepository;
import com.budgies.finance.api.ApiException;
import com.budgies.finance.banking.model.BankConnection;
import com.budgies.finance.banking.repository.BankConnectionRepository;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class BankConnectionCleanupService {

    private final BankConnectionRepository connectionRepository;
    private final AccountRepository accountRepository;
    private final FinancialTransactionRepository transactionRepository;

    public BankConnectionCleanupService(
            BankConnectionRepository connectionRepository,
            AccountRepository accountRepository,
            FinancialTransactionRepository transactionRepository
    ) {
        this.connectionRepository = connectionRepository;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public void removeLocalData(UUID userId, UUID connectionId, String provider) {
        BankConnection connection = connectionRepository.findForUpdate(connectionId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Bank connection was not found."));
        List<Account> accounts = accountRepository.findAllByUser_IdAndExternalProvider(userId, provider);
        accounts.forEach(account -> transactionRepository.deleteAllByAccountId(account.getId()));
        accountRepository.deleteAll(accounts);
        accountRepository.flush();
        connectionRepository.delete(connection);
        connectionRepository.flush();
    }
}

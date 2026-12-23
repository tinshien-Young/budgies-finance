package com.budgies.finance.banking.service;

import com.budgies.finance.account.model.Account;
import com.budgies.finance.account.model.AccountType;
import com.budgies.finance.account.repository.AccountRepository;
import com.budgies.finance.api.ApiException;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.banking.model.BankConnection;
import com.budgies.finance.banking.repository.BankConnectionRepository;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BankConnectionCleanupServiceTest {

    @Mock BankConnectionRepository connectionRepository;
    @Mock AccountRepository accountRepository;
    @Mock FinancialTransactionRepository transactionRepository;

    private BankConnectionCleanupService service;

    private User user;
    private UUID userId;
    private UUID connectionId;

    @BeforeEach
    void setUp() {
        service = new BankConnectionCleanupService(connectionRepository, accountRepository, transactionRepository);
        user = new User("owner@example.test", "unused-hash", "Owner");
        userId = UUID.randomUUID();
        connectionId = UUID.randomUUID();
    }

    @Test
    void removesTransactionsAccountsAndTheConnectionItself() {
        BankConnection connection = new BankConnection(user, "basiq", "ext-1");
        Account account1 = new Account(user, "Everyday", AccountType.BANK, "AUD");
        Account account2 = new Account(user, "Savings", AccountType.BANK, "AUD");
        ReflectionTestUtils.setField(account1, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(account2, "id", UUID.randomUUID());
        when(connectionRepository.findForUpdate(connectionId, userId)).thenReturn(Optional.of(connection));
        when(accountRepository.findAllByUser_IdAndExternalProvider(userId, "basiq"))
                .thenReturn(List.of(account1, account2));

        service.removeLocalData(userId, connectionId, "basiq");

        verify(transactionRepository).deleteAllByAccountId(account1.getId());
        verify(transactionRepository).deleteAllByAccountId(account2.getId());
        verify(accountRepository).deleteAll(List.of(account1, account2));
        verify(accountRepository).flush();
        verify(connectionRepository).delete(connection);
        verify(connectionRepository).flush();
    }

    @Test
    void removeLocalDataDoesNothingWhenTheUserHasNoAccountsForTheProvider() {
        BankConnection connection = new BankConnection(user, "basiq", "ext-1");
        when(connectionRepository.findForUpdate(connectionId, userId)).thenReturn(Optional.of(connection));
        when(accountRepository.findAllByUser_IdAndExternalProvider(userId, "basiq")).thenReturn(List.of());

        service.removeLocalData(userId, connectionId, "basiq");

        verify(transactionRepository, never()).deleteAllByAccountId(any());
        verify(accountRepository).deleteAll(List.of());
        verify(connectionRepository).delete(connection);
    }

    @Test
    void rejectsACleanupForAConnectionThatDoesNotBelongToTheUser() {
        when(connectionRepository.findForUpdate(connectionId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.removeLocalData(userId, connectionId, "basiq"))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(HttpStatus.NOT_FOUND));
        verify(accountRepository, never()).findAllByUser_IdAndExternalProvider(any(), any());
    }
}

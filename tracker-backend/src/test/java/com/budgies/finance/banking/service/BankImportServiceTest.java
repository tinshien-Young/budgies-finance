package com.budgies.finance.banking.service;

import com.budgies.finance.account.model.Account;
import com.budgies.finance.account.model.AccountType;
import com.budgies.finance.account.repository.AccountRepository;
import com.budgies.finance.api.ApiException;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.banking.model.BankConnection;
import com.budgies.finance.banking.model.BankConnectionStatus;
import com.budgies.finance.banking.provider.BankProviderAccount;
import com.budgies.finance.banking.provider.BankProviderTransaction;
import com.budgies.finance.banking.provider.BankSnapshot;
import com.budgies.finance.banking.repository.BankConnectionRepository;
import com.budgies.finance.category.model.Category;
import com.budgies.finance.category.model.CategoryType;
import com.budgies.finance.category.service.CategoryMappingService;
import com.budgies.finance.transaction.model.FinancialTransaction;
import com.budgies.finance.transaction.model.TransactionSource;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BankImportServiceTest {

    @Mock BankConnectionRepository connectionRepository;
    @Mock com.budgies.finance.auth.repository.UserRepository userRepository;
    @Mock AccountRepository accountRepository;
    @Mock FinancialTransactionRepository transactionRepository;
    @Mock CategoryMappingService categoryMappingService;
    @Mock CategoryMappingService.MappingSession mappingSession;

    private BankImportService service;

    private User user;
    private UUID userId;
    private UUID connectionId;
    private BankConnection connection;

    @BeforeEach
    void setUp() {
        service = new BankImportService(
                connectionRepository, userRepository, accountRepository, transactionRepository, categoryMappingService);
        user = new User("owner@example.test", "unused-hash", "Owner");
        userId = UUID.randomUUID();
        connectionId = UUID.randomUUID();
        connection = new BankConnection(user, "basiq", "ext-user-1");
        lenient().when(connectionRepository.findForUpdate(connectionId, userId)).thenReturn(Optional.of(connection));
        lenient().when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        lenient().when(categoryMappingService.begin()).thenReturn(mappingSession);
    }

    private BankSnapshot snapshot(List<BankProviderAccount> accounts, List<BankProviderTransaction> transactions, int ignored) {
        return new BankSnapshot(BankConnectionStatus.CONNECTED, accounts, transactions, ignored);
    }

    @Test
    void createsANewAccountWhenNoLocalAccountMatchesTheExternalId() {
        when(accountRepository.findAllByUser_IdOrderByNameAsc(userId)).thenReturn(List.of());
        when(accountRepository.findAllByUser_IdAndExternalProvider(userId, "basiq")).thenReturn(List.of());
        when(transactionRepository.findAllByAccountUserIdAndExternalProvider(userId, "basiq")).thenReturn(List.of());
        var providerAccount = new BankProviderAccount("ext-acc-1", "Everyday", "Big Bank", new BigDecimal("150.00"), "AUD");
        BankSnapshot snapshot = snapshot(List.of(providerAccount), List.of(), 0);

        var result = service.importSnapshot(userId, connectionId, "basiq", snapshot);

        assertThat(result.accountCount()).isEqualTo(1);
        assertThat(result.createdAccounts()).isEqualTo(1);
        Account saved = capturedSavedAccounts().get(0);
        assertThat(saved.getName()).isEqualTo("Everyday");
        assertThat(saved.getBalance()).isEqualByComparingTo("150.00");
        assertThat(saved.getType()).isEqualTo(AccountType.BANK);
    }

    @Test
    void defaultsANewAccountsBalanceToZeroWhenTheProviderOmitsIt() {
        when(accountRepository.findAllByUser_IdOrderByNameAsc(userId)).thenReturn(List.of());
        when(accountRepository.findAllByUser_IdAndExternalProvider(userId, "basiq")).thenReturn(List.of());
        when(transactionRepository.findAllByAccountUserIdAndExternalProvider(userId, "basiq")).thenReturn(List.of());
        var providerAccount = new BankProviderAccount("ext-acc-1", "Everyday", "Big Bank", null, "AUD");
        BankSnapshot snapshot = snapshot(List.of(providerAccount), List.of(), 0);

        service.importSnapshot(userId, connectionId, "basiq", snapshot);

        Account saved = capturedSavedAccounts().get(0);
        assertThat(saved.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void resolvesANameCollisionByAppendingASuffix() {
        Account existingLocalAccount = new Account(user, "Everyday", AccountType.MANUAL, "AUD");
        when(accountRepository.findAllByUser_IdOrderByNameAsc(userId)).thenReturn(List.of(existingLocalAccount));
        when(accountRepository.findAllByUser_IdAndExternalProvider(userId, "basiq")).thenReturn(List.of());
        when(transactionRepository.findAllByAccountUserIdAndExternalProvider(userId, "basiq")).thenReturn(List.of());
        var providerAccount = new BankProviderAccount("ext-acc-1", "Everyday", "Big Bank", new BigDecimal("10.00"), "AUD");
        BankSnapshot snapshot = snapshot(List.of(providerAccount), List.of(), 0);

        service.importSnapshot(userId, connectionId, "basiq", snapshot);

        Account saved = capturedSavedAccounts().get(0);
        assertThat(saved.getName()).isEqualTo("Everyday (2)");
    }

    @Test
    void syncsAnExistingBankAccountInPlaceInsteadOfCreatingADuplicate() {
        Account existingBankAccount = Account.bankAccount(
                user, "Everyday", "Old Bank", "basiq", "ext-acc-1", new BigDecimal("10.00"), "AUD");
        when(accountRepository.findAllByUser_IdOrderByNameAsc(userId)).thenReturn(List.of(existingBankAccount));
        when(accountRepository.findAllByUser_IdAndExternalProvider(userId, "basiq")).thenReturn(List.of(existingBankAccount));
        when(transactionRepository.findAllByAccountUserIdAndExternalProvider(userId, "basiq")).thenReturn(List.of());
        var providerAccount = new BankProviderAccount("ext-acc-1", "Everyday", "New Bank", new BigDecimal("99.00"), "AUD");
        BankSnapshot snapshot = snapshot(List.of(providerAccount), List.of(), 0);

        var result = service.importSnapshot(userId, connectionId, "basiq", snapshot);

        assertThat(result.createdAccounts()).isZero();
        assertThat(existingBankAccount.getInstitutionName()).isEqualTo("New Bank");
        assertThat(existingBankAccount.getBalance()).isEqualByComparingTo("99.00");
    }

    @Test
    void ignoresATransactionWhoseAccountIsNotInTheSnapshot() {
        when(accountRepository.findAllByUser_IdOrderByNameAsc(userId)).thenReturn(List.of());
        when(accountRepository.findAllByUser_IdAndExternalProvider(userId, "basiq")).thenReturn(List.of());
        when(transactionRepository.findAllByAccountUserIdAndExternalProvider(userId, "basiq")).thenReturn(List.of());
        var orphanTransaction = new BankProviderTransaction(
                "ext-txn-1", "unknown-account", new BigDecimal("-20.00"), "Coffee",
                LocalDate.now(), "posted", "food", "Cafe", "Food");
        BankSnapshot snapshot = snapshot(List.of(), List.of(orphanTransaction), 0);

        var result = service.importSnapshot(userId, connectionId, "basiq", snapshot);

        assertThat(result.ignoredRecords()).isEqualTo(1);
        assertThat(result.createdTransactions()).isZero();
        verify(mappingSession, never()).resolveProviderCategory(any(), anyString(), anyString(), anyString());
        verify(transactionRepository).saveAll(List.of());
    }

    @Test
    void createsANewTransactionAndResolvesItsCategoryBecauseNoneExistedBefore() {
        Account account = Account.bankAccount(
                user, "Everyday", "Big Bank", "basiq", "ext-acc-1", new BigDecimal("100.00"), "AUD");
        when(accountRepository.findAllByUser_IdOrderByNameAsc(userId)).thenReturn(List.of(account));
        when(accountRepository.findAllByUser_IdAndExternalProvider(userId, "basiq")).thenReturn(List.of(account));
        when(transactionRepository.findAllByAccountUserIdAndExternalProvider(userId, "basiq")).thenReturn(List.of());
        var providerAccount = new BankProviderAccount("ext-acc-1", "Everyday", "Big Bank", new BigDecimal("100.00"), "AUD");
        var providerTransaction = new BankProviderTransaction(
                "ext-txn-1", "ext-acc-1", new BigDecimal("-20.00"), "Coffee",
                LocalDate.of(2026, 1, 5), "posted", "food", "Cafe", "Food");
        BankSnapshot snapshot = snapshot(List.of(providerAccount), List.of(providerTransaction), 0);
        Category coffeeCategory = new Category(user, "Food", CategoryType.expense);
        when(mappingSession.resolveProviderCategory(
                new BigDecimal("-20.00"), "food", "Cafe", "Food")).thenReturn(coffeeCategory);

        var result = service.importSnapshot(userId, connectionId, "basiq", snapshot);

        assertThat(result.createdTransactions()).isEqualTo(1);
        assertThat(result.updatedTransactions()).isZero();
        FinancialTransaction saved = capturedSavedTransactions().get(0);
        assertThat(saved.getAccount()).isSameAs(account);
        assertThat(saved.getCategory()).isSameAs(coffeeCategory);
        assertThat(saved.getAmount()).isEqualByComparingTo("-20.00");
        assertThat(saved.getDescription()).isEqualTo("Coffee");
        assertThat(saved.getSource()).isEqualTo(TransactionSource.API);
    }

    @Test
    void updatesAnExistingTransactionWithoutRemappingItsCategoryWhenTheSignIsUnchanged() {
        Account account = Account.bankAccount(
                user, "Everyday", "Big Bank", "basiq", "ext-acc-1", new BigDecimal("100.00"), "AUD");
        Category existingCategory = new Category(user, "Food", CategoryType.expense);
        FinancialTransaction existing = FinancialTransaction.apiTransaction(
                account, existingCategory, new BigDecimal("-15.00"), "Old description",
                LocalDate.of(2026, 1, 1), "basiq", "ext-txn-1", "pending");
        when(accountRepository.findAllByUser_IdOrderByNameAsc(userId)).thenReturn(List.of(account));
        when(accountRepository.findAllByUser_IdAndExternalProvider(userId, "basiq")).thenReturn(List.of(account));
        when(transactionRepository.findAllByAccountUserIdAndExternalProvider(userId, "basiq")).thenReturn(List.of(existing));
        var providerAccount = new BankProviderAccount("ext-acc-1", "Everyday", "Big Bank", new BigDecimal("100.00"), "AUD");
        var providerTransaction = new BankProviderTransaction(
                "ext-txn-1", "ext-acc-1", new BigDecimal("-20.00"), "Coffee",
                LocalDate.of(2026, 1, 5), "posted", "food", "Cafe", "Food");
        BankSnapshot snapshot = snapshot(List.of(providerAccount), List.of(providerTransaction), 0);

        var result = service.importSnapshot(userId, connectionId, "basiq", snapshot);

        assertThat(result.createdTransactions()).isZero();
        assertThat(result.updatedTransactions()).isEqualTo(1);
        assertThat(existing.getAmount()).isEqualByComparingTo("-20.00");
        assertThat(existing.getDescription()).isEqualTo("Coffee");
        assertThat(existing.getCategory()).isSameAs(existingCategory);
        verify(mappingSession, never()).resolveProviderCategory(any(), anyString(), anyString(), anyString());
    }

    @Test
    void remapsTheCategoryWhenAnExistingTransactionFlipsFromExpenseToIncome() {
        Account account = Account.bankAccount(
                user, "Everyday", "Big Bank", "basiq", "ext-acc-1", new BigDecimal("100.00"), "AUD");
        Category expenseCategory = new Category(user, "Food", CategoryType.expense);
        FinancialTransaction existing = FinancialTransaction.apiTransaction(
                account, expenseCategory, new BigDecimal("-20.00"), "Refund pending",
                LocalDate.of(2026, 1, 1), "basiq", "ext-txn-1", "pending");
        when(accountRepository.findAllByUser_IdOrderByNameAsc(userId)).thenReturn(List.of(account));
        when(accountRepository.findAllByUser_IdAndExternalProvider(userId, "basiq")).thenReturn(List.of(account));
        when(transactionRepository.findAllByAccountUserIdAndExternalProvider(userId, "basiq")).thenReturn(List.of(existing));
        var providerAccount = new BankProviderAccount("ext-acc-1", "Everyday", "Big Bank", new BigDecimal("100.00"), "AUD");
        var providerTransaction = new BankProviderTransaction(
                "ext-txn-1", "ext-acc-1", new BigDecimal("20.00"), "Refund",
                LocalDate.of(2026, 1, 5), "posted", "refund", "Refund", "Refund");
        BankSnapshot snapshot = snapshot(List.of(providerAccount), List.of(providerTransaction), 0);
        Category refundCategory = new Category(user, "Refunds", CategoryType.income);
        when(mappingSession.resolveProviderCategory(
                new BigDecimal("20.00"), "refund", "Refund", "Refund")).thenReturn(refundCategory);

        service.importSnapshot(userId, connectionId, "basiq", snapshot);

        assertThat(existing.getCategory()).isSameAs(refundCategory);
    }

    @Test
    void removesStalePendingTransactionsThatNoLongerAppearInTheSnapshot() {
        Account account = Account.bankAccount(
                user, "Everyday", "Big Bank", "basiq", "ext-acc-1", new BigDecimal("100.00"), "AUD");
        FinancialTransaction stalePending = FinancialTransaction.apiTransaction(
                account, null, new BigDecimal("-5.00"), "Old pending",
                LocalDate.of(2025, 12, 1), "basiq", "ext-txn-old", "pending");
        FinancialTransaction postedUntouched = FinancialTransaction.apiTransaction(
                account, null, new BigDecimal("-5.00"), "Already posted",
                LocalDate.of(2025, 12, 1), "basiq", "ext-txn-posted", "posted");
        when(accountRepository.findAllByUser_IdOrderByNameAsc(userId)).thenReturn(List.of(account));
        when(accountRepository.findAllByUser_IdAndExternalProvider(userId, "basiq")).thenReturn(List.of(account));
        when(transactionRepository.findAllByAccountUserIdAndExternalProvider(userId, "basiq"))
                .thenReturn(List.of(stalePending, postedUntouched));
        var providerAccount = new BankProviderAccount("ext-acc-1", "Everyday", "Big Bank", new BigDecimal("100.00"), "AUD");
        BankSnapshot snapshot = snapshot(List.of(providerAccount), List.of(), 0);

        var result = service.importSnapshot(userId, connectionId, "basiq", snapshot);

        assertThat(result.removedPendingTransactions()).isEqualTo(1);
        verify(transactionRepository).deleteAll(List.of(stalePending));
    }

    @Test
    void marksTheConnectionSyncedWithTheSnapshotStatusAndTimestamp() {
        when(accountRepository.findAllByUser_IdOrderByNameAsc(userId)).thenReturn(List.of());
        when(accountRepository.findAllByUser_IdAndExternalProvider(userId, "basiq")).thenReturn(List.of());
        when(transactionRepository.findAllByAccountUserIdAndExternalProvider(userId, "basiq")).thenReturn(List.of());
        BankSnapshot snapshot = snapshot(List.of(), List.of(), 0);

        var result = service.importSnapshot(userId, connectionId, "basiq", snapshot);

        assertThat(connection.getStatus()).isEqualTo(BankConnectionStatus.CONNECTED);
        assertThat(connection.getLastSyncedAt()).isEqualTo(result.syncedAt());
        verify(connectionRepository).saveAndFlush(connection);
    }

    @Test
    void rejectsAConnectionThatDoesNotBelongToTheUser() {
        when(connectionRepository.findForUpdate(connectionId, userId)).thenReturn(Optional.empty());
        BankSnapshot snapshot = snapshot(List.of(), List.of(), 0);

        assertThatThrownBy(() -> service.importSnapshot(userId, connectionId, "basiq", snapshot))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void rejectsAnUnauthenticatedUser() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());
        BankSnapshot snapshot = snapshot(List.of(), List.of(), 0);

        assertThatThrownBy(() -> service.importSnapshot(userId, connectionId, "basiq", snapshot))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @SuppressWarnings("unchecked")
    private List<Account> capturedSavedAccounts() {
        ArgumentCaptor<List<Account>> captor = ArgumentCaptor.forClass(List.class);
        verify(accountRepository).saveAllAndFlush(captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private List<FinancialTransaction> capturedSavedTransactions() {
        ArgumentCaptor<List<FinancialTransaction>> captor = ArgumentCaptor.forClass(List.class);
        verify(transactionRepository).saveAll(captor.capture());
        return captor.getValue();
    }
}

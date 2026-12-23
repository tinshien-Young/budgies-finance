package com.budgies.finance.banking.service;

import com.budgies.finance.account.repository.AccountRepository;
import com.budgies.finance.api.ApiException;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.auth.repository.UserRepository;
import com.budgies.finance.banking.model.BankConnection;
import com.budgies.finance.banking.model.BankConnectionStatus;
import com.budgies.finance.banking.provider.BankAuthLink;
import com.budgies.finance.banking.provider.BankDataProvider;
import com.budgies.finance.banking.provider.BankSnapshot;
import com.budgies.finance.banking.repository.BankConnectionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BankConnectionServiceTest {

    @Mock BankDataProvider provider;
    @Mock BankConnectionRepository connectionRepository;
    @Mock UserRepository userRepository;
    @Mock AccountRepository accountRepository;
    @Mock BankImportService importService;
    @Mock BankConnectionCleanupService cleanupService;

    private BankConnectionService service;

    private User user;
    private UUID userId;

    @BeforeEach
    void setUp() {
        service = new BankConnectionService(
                provider, connectionRepository, userRepository, accountRepository, importService, cleanupService);
        user = new User("owner@example.test", "unused-hash", "Owner");
        userId = UUID.randomUUID();
    }

    @Test
    void listMapsEachConnectionWithItsAccountCount() {
        BankConnection connection = new BankConnection(user, "basiq", "ext-1");
        when(connectionRepository.findAllByUser_IdOrderByCreatedAtAsc(userId)).thenReturn(List.of(connection));
        when(accountRepository.countByUser_IdAndExternalProvider(userId, "basiq")).thenReturn(3L);

        var result = service.list(userId);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).provider()).isEqualTo("basiq");
        assertThat(result.get(0).accountCount()).isEqualTo(3L);
        assertThat(result.get(0).status()).isEqualTo("awaiting-consent");
    }

    @Test
    void createLinkReusesAnExistingConnectionForTheSameProvider() {
        when(provider.providerName()).thenReturn("basiq");
        BankConnection connection = new BankConnection(user, "basiq", "ext-1");
        when(connectionRepository.findByUser_IdAndProvider(userId, "basiq")).thenReturn(Optional.of(connection));
        Instant expiresAt = Instant.now().plusSeconds(600);
        when(provider.createAuthLink("ext-1", "0400000000"))
                .thenReturn(new BankAuthLink("https://provider.example/auth", expiresAt));

        var result = service.createLink(userId, "0400000000");

        assertThat(result.url()).isEqualTo("https://provider.example/auth");
        assertThat(result.expiresAt()).isEqualTo(expiresAt);
        assertThat(connection.getStatus()).isEqualTo(BankConnectionStatus.AWAITING_CONSENT);
        verify(provider, never()).createUser(anyString());
        verify(connectionRepository).saveAndFlush(connection);
    }

    @Test
    void createLinkCreatesAProviderUserWhenNoConnectionExistsYet() {
        when(provider.providerName()).thenReturn("basiq");
        when(connectionRepository.findByUser_IdAndProvider(userId, "basiq")).thenReturn(Optional.empty());
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(provider.createUser(user.getEmail())).thenReturn("ext-new");
        when(connectionRepository.saveAndFlush(any(BankConnection.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(provider.createAuthLink(eq("ext-new"), anyString()))
                .thenReturn(new BankAuthLink("https://provider.example/auth", Instant.now()));

        var result = service.createLink(userId, "0400000000");

        assertThat(result.url()).isEqualTo("https://provider.example/auth");
        verify(provider).createUser(user.getEmail());
        verify(connectionRepository, times(2)).saveAndFlush(any(BankConnection.class));
    }

    @Test
    void createLinkRejectsAnUnauthenticatedUserWhenCreatingAProviderUser() {
        when(provider.providerName()).thenReturn("basiq");
        when(connectionRepository.findByUser_IdAndProvider(userId, "basiq")).thenReturn(Optional.empty());
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createLink(userId, "0400000000"))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(HttpStatus.UNAUTHORIZED));
        verify(provider, never()).createUser(anyString());
    }

    @Test
    void createLinkFallsBackToTheConcurrentlyCreatedConnectionOnADuplicateKey() {
        when(provider.providerName()).thenReturn("basiq");
        when(connectionRepository.findByUser_IdAndProvider(userId, "basiq"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(new BankConnection(user, "basiq", "ext-raced")));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(provider.createUser(user.getEmail())).thenReturn("ext-new");
        when(connectionRepository.saveAndFlush(any(BankConnection.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(provider.createAuthLink(eq("ext-raced"), anyString()))
                .thenReturn(new BankAuthLink("https://provider.example/auth", Instant.now()));

        var result = service.createLink(userId, "0400000000");

        assertThat(result.url()).isEqualTo("https://provider.example/auth");
    }

    @Test
    void createLinkRaisesAConflictWhenTheRacedConnectionCannotBeFoundEither() {
        when(provider.providerName()).thenReturn("basiq");
        when(connectionRepository.findByUser_IdAndProvider(userId, "basiq")).thenReturn(Optional.empty());
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(provider.createUser(user.getEmail())).thenReturn("ext-new");
        when(connectionRepository.saveAndFlush(any(BankConnection.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> service.createLink(userId, "0400000000"))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void syncDelegatesToTheImportServiceAndTranslatesTheStatus() {
        UUID connectionId = UUID.randomUUID();
        BankConnection connection = new BankConnection(user, "basiq", "ext-1");
        when(connectionRepository.findByIdAndUser_Id(connectionId, userId)).thenReturn(Optional.of(connection));
        when(provider.providerName()).thenReturn("basiq");
        BankSnapshot snapshot = new BankSnapshot(BankConnectionStatus.AWAITING_CONSENT, List.of(), List.of(), 0);
        when(provider.fetchSnapshot("ext-1")).thenReturn(snapshot);
        Instant syncedAt = Instant.now();
        var importResult = new BankImportService.ImportResult(2, 1, 3, 4, 1, 0, syncedAt);
        when(importService.importSnapshot(userId, connectionId, "basiq", snapshot)).thenReturn(importResult);

        var result = service.sync(userId, connectionId);

        assertThat(result.status()).isEqualTo("awaiting-consent");
        assertThat(result.accountCount()).isEqualTo(2);
        assertThat(result.createdAccounts()).isEqualTo(1);
        assertThat(result.createdTransactions()).isEqualTo(3);
        assertThat(result.updatedTransactions()).isEqualTo(4);
        assertThat(result.removedPendingTransactions()).isEqualTo(1);
        assertThat(result.syncedAt()).isEqualTo(syncedAt);
    }

    @Test
    void syncRejectsAConnectionOwnedByAnotherUser() {
        UUID connectionId = UUID.randomUUID();
        when(connectionRepository.findByIdAndUser_Id(connectionId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.sync(userId, connectionId))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(HttpStatus.NOT_FOUND));
        verify(importService, never()).importSnapshot(any(), any(), any(), any());
    }

    @Test
    void syncRejectsAConnectionThatBelongsToADifferentConfiguredProvider() {
        UUID connectionId = UUID.randomUUID();
        BankConnection connection = new BankConnection(user, "legacy-provider", "ext-1");
        when(connectionRepository.findByIdAndUser_Id(connectionId, userId)).thenReturn(Optional.of(connection));
        when(provider.providerName()).thenReturn("basiq");

        assertThatThrownBy(() -> service.sync(userId, connectionId))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(HttpStatus.CONFLICT));
        verify(provider, never()).fetchSnapshot(any());
    }

    @Test
    void disconnectDeletesTheProviderUserAndLocalData() {
        UUID connectionId = UUID.randomUUID();
        BankConnection connection = new BankConnection(user, "basiq", "ext-1");
        when(connectionRepository.findByIdAndUser_Id(connectionId, userId)).thenReturn(Optional.of(connection));
        when(provider.providerName()).thenReturn("basiq");

        service.disconnect(userId, connectionId);

        verify(provider).deleteUser("ext-1");
        verify(cleanupService).removeLocalData(userId, connectionId, "basiq");
    }

    @Test
    void disconnectAllForUserProcessesEveryConnectionForThatUser() {
        BankConnection first = new BankConnection(user, "basiq", "ext-1");
        BankConnection second = new BankConnection(user, "basiq", "ext-2");
        when(connectionRepository.findAllByUser_IdOrderByCreatedAtAsc(userId)).thenReturn(List.of(first, second));
        when(provider.providerName()).thenReturn("basiq");

        service.disconnectAllForUser(userId);

        verify(provider).deleteUser("ext-1");
        verify(provider).deleteUser("ext-2");
        verify(cleanupService, times(2)).removeLocalData(eq(userId), any(), eq("basiq"));
    }
}

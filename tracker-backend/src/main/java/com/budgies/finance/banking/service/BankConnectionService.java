package com.budgies.finance.banking.service;

import com.budgies.finance.account.repository.AccountRepository;
import com.budgies.finance.api.ApiException;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.auth.repository.UserRepository;
import com.budgies.finance.banking.dto.BankAuthLinkResponse;
import com.budgies.finance.banking.dto.BankConnectionResponse;
import com.budgies.finance.banking.dto.BankSyncResponse;
import com.budgies.finance.banking.model.BankConnection;
import com.budgies.finance.banking.provider.BankAuthLink;
import com.budgies.finance.banking.provider.BankDataProvider;
import com.budgies.finance.banking.provider.BankSnapshot;
import com.budgies.finance.banking.repository.BankConnectionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class BankConnectionService {

    private final BankDataProvider provider;
    private final BankConnectionRepository connectionRepository;
    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final BankImportService importService;
    private final BankConnectionCleanupService cleanupService;

    public BankConnectionService(
            BankDataProvider provider,
            BankConnectionRepository connectionRepository,
            UserRepository userRepository,
            AccountRepository accountRepository,
            BankImportService importService,
            BankConnectionCleanupService cleanupService
    ) {
        this.provider = provider;
        this.connectionRepository = connectionRepository;
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.importService = importService;
        this.cleanupService = cleanupService;
    }

    public List<BankConnectionResponse> list(UUID userId) {
        return connectionRepository.findAllByUser_IdOrderByCreatedAtAsc(userId).stream()
                .map(connection -> BankConnectionResponse.from(
                        connection,
                        accountRepository.countByUser_IdAndExternalProvider(
                                userId,
                                connection.getProvider()
                        )
                ))
                .toList();
    }

    public BankAuthLinkResponse createLink(UUID userId, String mobile) {
        provider.requireConfigured();
        BankConnection connection = connectionRepository
                .findByUser_IdAndProvider(userId, provider.providerName())
                .orElseGet(() -> createProviderUser(userId));

        BankAuthLink link = provider.createAuthLink(connection.getExternalUserId(), mobile);
        connection.markAwaitingConsent();
        connectionRepository.saveAndFlush(connection);
        return new BankAuthLinkResponse(
                connection.getId(),
                connection.getProvider(),
                link.url(),
                link.expiresAt()
        );
    }

    public BankSyncResponse sync(UUID userId, UUID connectionId) {
        BankConnection connection = ownedConnection(userId, connectionId);
        ensureMatchingProvider(connection);
        BankSnapshot snapshot = provider.fetchSnapshot(connection.getExternalUserId());
        BankImportService.ImportResult result = importService.importSnapshot(
                userId,
                connectionId,
                connection.getProvider(),
                snapshot
        );
        String status = snapshot.status().name().toLowerCase(Locale.ROOT).replace('_', '-');
        return new BankSyncResponse(
                connectionId,
                status,
                result.accountCount(),
                result.createdAccounts(),
                result.createdTransactions(),
                result.updatedTransactions(),
                result.removedPendingTransactions(),
                result.ignoredRecords(),
                result.syncedAt()
        );
    }

    public void disconnect(UUID userId, UUID connectionId) {
        BankConnection connection = ownedConnection(userId, connectionId);
        ensureMatchingProvider(connection);
        provider.deleteUser(connection.getExternalUserId());
        cleanupService.removeLocalData(userId, connectionId, connection.getProvider());
    }

    public void disconnectAllForUser(UUID userId) {
        List<BankConnection> connections = connectionRepository.findAllByUser_IdOrderByCreatedAtAsc(userId);
        for (BankConnection connection : connections) {
            ensureMatchingProvider(connection);
            provider.deleteUser(connection.getExternalUserId());
            cleanupService.removeLocalData(userId, connection.getId(), connection.getProvider());
        }
    }

    private BankConnection createProviderUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required."));
        String externalUserId = provider.createUser(user.getEmail());
        try {
            return connectionRepository.saveAndFlush(
                    new BankConnection(user, provider.providerName(), externalUserId)
            );
        } catch (DataIntegrityViolationException exception) {
            return connectionRepository.findByUser_IdAndProvider(userId, provider.providerName())
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.CONFLICT,
                            "A bank connection is already being created.",
                            exception
                    ));
        }
    }

    private BankConnection ownedConnection(UUID userId, UUID connectionId) {
        return connectionRepository.findByIdAndUser_Id(connectionId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Bank connection was not found."));
    }

    private void ensureMatchingProvider(BankConnection connection) {
        if (!provider.providerName().equals(connection.getProvider())) {
            throw new ApiException(HttpStatus.CONFLICT, "The configured bank provider cannot manage this connection.");
        }
        provider.requireConfigured();
    }
}

package com.budgies.finance.banking.model;

import com.budgies.finance.auth.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "bank_connections",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_bank_connections_user_provider",
                columnNames = {"user_id", "provider"}
        )
)
public class BankConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 40)
    private String provider;

    @Column(name = "external_user_id", nullable = false, length = 255)
    private String externalUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private BankConnectionStatus status;

    @Column(name = "last_synced_at")
    private Instant lastSyncedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected BankConnection() {
    }

    public BankConnection(User user, String provider, String externalUserId) {
        this.user = user;
        this.provider = provider;
        this.externalUserId = externalUserId;
        this.status = BankConnectionStatus.AWAITING_CONSENT;
    }

    @PrePersist
    private void setCreationTimestamps() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    private void setUpdateTimestamp() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getProvider() {
        return provider;
    }

    public String getExternalUserId() {
        return externalUserId;
    }

    public BankConnectionStatus getStatus() {
        return status;
    }

    public Instant getLastSyncedAt() {
        return lastSyncedAt;
    }

    public void markAwaitingConsent() {
        status = BankConnectionStatus.AWAITING_CONSENT;
    }

    public void markError() {
        status = BankConnectionStatus.ERROR;
    }

    public void markSynced(BankConnectionStatus status, Instant syncedAt) {
        this.status = status;
        this.lastSyncedAt = syncedAt;
    }
}

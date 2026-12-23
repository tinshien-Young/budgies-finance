package com.budgies.finance.account.model;

import com.budgies.finance.auth.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.ColumnTransformer;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 100)
    private String name;

    @Convert(converter = AccountTypeConverter.class)
    @Column(nullable = false, columnDefinition = "account_type")
    @ColumnTransformer(write = "?::account_type")
    private AccountType type;

    @Column(name = "institution_name", length = 150)
    private String institutionName;

    @Column(name = "external_account_id", length = 255)
    private String externalAccountId;

    @Column(name = "external_provider", length = 40)
    private String externalProvider;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal balance;

    @Column(nullable = false, length = 3, columnDefinition = "CHAR(3)")
    @JdbcTypeCode(SqlTypes.CHAR)
    private String currency;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected Account() {
    }

    public Account(User user, String name, AccountType type, String currency) {
        this.user = user;
        this.name = name;
        this.type = type;
        this.currency = currency;
        this.balance = BigDecimal.ZERO.setScale(2);
    }

    public static Account bankAccount(
            User user,
            String name,
            String institutionName,
            String externalProvider,
            String externalAccountId,
            BigDecimal balance,
            String currency
    ) {
        Account account = new Account(user, name, AccountType.BANK, currency);
        account.institutionName = institutionName;
        account.externalProvider = externalProvider;
        account.externalAccountId = externalAccountId;
        account.balance = balance;
        return account;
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

    public String getName() {
        return name;
    }

    public AccountType getType() {
        return type;
    }

    public String getInstitutionName() {
        return institutionName;
    }

    public String getExternalAccountId() {
        return externalAccountId;
    }

    public String getExternalProvider() {
        return externalProvider;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public String getCurrency() {
        return currency;
    }

    public void updateDetails(String name, String currency) {
        this.name = name;
        this.currency = currency;
    }

    public void adjustBalance(BigDecimal amount) {
        balance = balance.add(amount);
    }

    public void setStatementBalance(BigDecimal statementBalance) {
        balance = statementBalance;
    }

    public void syncBankDetails(String institutionName, BigDecimal providerBalance, String currency) {
        this.institutionName = institutionName;
        this.currency = currency;
        if (providerBalance != null) {
            balance = providerBalance;
        }
    }
}

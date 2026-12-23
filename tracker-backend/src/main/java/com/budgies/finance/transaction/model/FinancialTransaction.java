package com.budgies.finance.transaction.model;

import com.budgies.finance.account.model.Account;
import com.budgies.finance.category.model.Category;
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
import org.hibernate.annotations.ColumnTransformer;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "transactions")
public class FinancialTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "transaction_date", nullable = false)
    private LocalDate transactionDate;

    @Convert(converter = TransactionSourceConverter.class)
    @Column(nullable = false, columnDefinition = "transaction_source")
    @ColumnTransformer(write = "?::transaction_source")
    private TransactionSource source;

    @Column(name = "external_provider", length = 40)
    private String externalProvider;

    @Column(name = "external_transaction_id", length = 255)
    private String externalTransactionId;

    @Column(name = "external_status", length = 20)
    private String externalStatus;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FinancialTransaction() {
    }

    public FinancialTransaction(
            Account account,
            Category category,
            BigDecimal amount,
            String description,
            LocalDate transactionDate,
            TransactionSource source
    ) {
        this.account = account;
        this.category = category;
        this.amount = amount;
        this.description = description;
        this.transactionDate = transactionDate;
        this.source = source;
    }

    public static FinancialTransaction apiTransaction(
            Account account,
            Category category,
            BigDecimal amount,
            String description,
            LocalDate transactionDate,
            String externalProvider,
            String externalTransactionId,
            String externalStatus
    ) {
        FinancialTransaction transaction = new FinancialTransaction(
                account,
                category,
                amount,
                description,
                transactionDate,
                TransactionSource.API
        );
        transaction.externalProvider = externalProvider;
        transaction.externalTransactionId = externalTransactionId;
        transaction.externalStatus = externalStatus;
        return transaction;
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

    public Account getAccount() {
        return account;
    }

    public Category getCategory() {
        return category;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getDescription() {
        return description;
    }

    public LocalDate getTransactionDate() {
        return transactionDate;
    }

    public TransactionSource getSource() {
        return source;
    }

    public String getExternalProvider() {
        return externalProvider;
    }

    public String getExternalTransactionId() {
        return externalTransactionId;
    }

    public String getExternalStatus() {
        return externalStatus;
    }

    public void update(
            Account account,
            Category category,
            BigDecimal amount,
            String description,
            LocalDate transactionDate
    ) {
        this.account = account;
        this.category = category;
        this.amount = amount;
        this.description = description;
        this.transactionDate = transactionDate;
    }

    public void syncApiDetails(
            Account account,
            BigDecimal amount,
            String description,
            LocalDate transactionDate,
            String externalStatus
    ) {
        if (this.amount.signum() != amount.signum()) {
            this.category = null;
        }
        this.account = account;
        this.amount = amount;
        this.description = description;
        this.transactionDate = transactionDate;
        this.externalStatus = externalStatus;
    }

    public void assignCategoryIfMissing(Category mappedCategory) {
        if (category == null) {
            category = mappedCategory;
        }
    }
}

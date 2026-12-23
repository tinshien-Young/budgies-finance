package com.budgies.finance.budget.model;

import com.budgies.finance.category.model.Category;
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
import org.hibernate.annotations.ColumnTransformer;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "budget_categories")
public class BudgetCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "budget_id", nullable = false)
    private Budget budget;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(name = "limit_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal limitAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "rule_type", nullable = false, columnDefinition = "budget_rule_type")
    @ColumnTransformer(write = "?::budget_rule_type")
    private BudgetRuleType ruleType;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected BudgetCategory() {
    }

    public BudgetCategory(Budget budget, Category category, BigDecimal limitAmount, BudgetRuleType ruleType) {
        this.budget = budget;
        this.category = category;
        this.limitAmount = limitAmount;
        this.ruleType = ruleType;
    }

    @PrePersist
    private void setCreationTimestamps() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    private void setUpdateTimestamp() { updatedAt = Instant.now(); }

    public UUID getId() { return id; }
    public Budget getBudget() { return budget; }
    public Category getCategory() { return category; }
    public BigDecimal getLimitAmount() { return limitAmount; }
    public BudgetRuleType getRuleType() { return ruleType; }

    public void update(BigDecimal limitAmount, BudgetRuleType ruleType) {
        this.limitAmount = limitAmount;
        this.ruleType = ruleType;
    }
}

package com.budgies.finance.alert.model;

import com.budgies.finance.auth.model.User;
import com.budgies.finance.budget.model.Budget;
import com.budgies.finance.category.model.Category;
import com.budgies.finance.goal.model.Goal;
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
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnTransformer;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "alerts")
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "budget_id")
    private Budget budget;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "goal_id")
    private Goal goal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "alert_type")
    @ColumnTransformer(read = "type::text", write = "?::alert_type")
    private AlertType type;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "triggered_at", nullable = false, updatable = false)
    private Instant triggeredAt;

    protected Alert() {
    }

    public Alert(User user, Budget budget, Category category, AlertType type, String message) {
        this.user = user;
        this.budget = budget;
        this.category = category;
        this.type = type;
        this.message = message;
    }

    public Alert(User user, Goal goal, AlertType type, String message) {
        this.user = user;
        this.goal = goal;
        this.type = type;
        this.message = message;
    }

    @PrePersist
    private void setTriggeredAt() {
        if (triggeredAt == null) {
            triggeredAt = Instant.now();
        }
    }

    public UUID getId() { return id; }
    public Budget getBudget() { return budget; }
    public Category getCategory() { return category; }
    public Goal getGoal() { return goal; }
    public AlertType getType() { return type; }
    public String getMessage() { return message; }
    public boolean isRead() { return read; }
    public Instant getTriggeredAt() { return triggeredAt; }
    public void markRead() { read = true; }
}

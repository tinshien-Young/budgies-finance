package com.budgies.finance.category.model;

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
import org.hibernate.annotations.ColumnTransformer;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "categories")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_category_id")
    private Category parentCategory;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "category_type")
    @ColumnTransformer(write = "?::category_type")
    private CategoryType type;

    @Column(name = "is_default", nullable = false)
    private boolean defaultCategory;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Category() {
    }

    public Category(User user, Category parentCategory, String name, CategoryType type, boolean defaultCategory) {
        this.user = user;
        this.parentCategory = parentCategory;
        this.name = name;
        this.type = type;
        this.defaultCategory = defaultCategory;
    }

    public Category(User user, String name, CategoryType type) {
        this(user, null, name, type, user == null);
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

    public Category getParentCategory() {
        return parentCategory;
    }

    public String getName() {
        return name;
    }

    public CategoryType getType() {
        return type;
    }

    public boolean isDefaultCategory() {
        return defaultCategory;
    }

    public boolean isOwnedBy(UUID userId) {
        return user != null && user.getId().equals(userId);
    }

    public void update(String name, CategoryType type, Category parentCategory) {
        this.name = name;
        this.type = type;
        this.parentCategory = parentCategory;
    }

    public void clearParentCategory() {
        parentCategory = null;
    }
}

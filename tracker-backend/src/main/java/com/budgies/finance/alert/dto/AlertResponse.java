package com.budgies.finance.alert.dto;

import com.budgies.finance.alert.model.Alert;

import java.time.Instant;
import java.util.UUID;

public record AlertResponse(
        UUID id,
        UUID budgetId,
        UUID categoryId,
        UUID goalId,
        String type,
        String message,
        boolean read,
        Instant triggeredAt
) {
    public static AlertResponse from(Alert alert) {
        return new AlertResponse(
                alert.getId(),
                alert.getBudget() == null ? null : alert.getBudget().getId(),
                alert.getCategory() == null ? null : alert.getCategory().getId(),
                alert.getGoal() == null ? null : alert.getGoal().getId(),
                alert.getType().name(),
                alert.getMessage(),
                alert.isRead(),
                alert.getTriggeredAt()
        );
    }
}

package com.budgies.finance.goal.dto;

import com.budgies.finance.goal.model.Goal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.UUID;

public record GoalResponse(
        UUID id,
        String name,
        BigDecimal targetAmount,
        BigDecimal currentAmount,
        BigDecimal progressPercent,
        LocalDate targetDate,
        String status
) {
    public static GoalResponse from(Goal goal) {
        BigDecimal progress = goal.getCurrentAmount()
                .multiply(BigDecimal.valueOf(100))
                .divide(goal.getTargetAmount(), 2, RoundingMode.HALF_UP);
        return new GoalResponse(
                goal.getId(), goal.getName(), goal.getTargetAmount(), goal.getCurrentAmount(),
                progress, goal.getTargetDate(), goal.getStatus().name()
        );
    }
}

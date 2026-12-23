package com.budgies.finance.goal.planning;

import java.time.Instant;
import java.util.List;

public record GoalPlanResponse(GoalPlanContext facts, Advice advice, Instant generatedAt) {
    public record Advice(String summary, List<String> suggestions, List<String> assumptions) {}
}

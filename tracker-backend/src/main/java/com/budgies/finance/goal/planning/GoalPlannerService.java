package com.budgies.finance.goal.planning;

import com.budgies.finance.api.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class GoalPlannerService {
    private final GoalPlanContextService context;
    private final GoalLlmClient client;
    private final Map<UUID, Instant> nextRequests = new HashMap<>();

    public GoalPlannerService(GoalPlanContextService context, GoalLlmClient client) {
        this.context = context;
        this.client = client;
    }

    public GoalPlanResponse plan(UUID userId, UUID goalId, GoalPlanRequest request) {
        // Authorize and finish database reads before making any external request.
        var facts = context.build(userId, goalId, request.currency());
        client.requireConfigured();
        reserveRequest(userId);
        return new GoalPlanResponse(facts, client.generate(facts, request.preferences()), Instant.now());
    }

    private synchronized void reserveRequest(UUID userId) {
        Instant now = Instant.now();
        nextRequests.entrySet().removeIf(entry -> !entry.getValue().isAfter(now));
        if (nextRequests.containsKey(userId) || nextRequests.size() >= 10_000) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Please wait 30 seconds between AI plan requests.");
        }
        nextRequests.put(userId, now.plusSeconds(30));
    }
}

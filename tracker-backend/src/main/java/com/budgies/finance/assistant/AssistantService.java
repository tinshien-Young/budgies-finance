package com.budgies.finance.assistant;

import com.budgies.finance.api.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class AssistantService {
    private final AssistantFactsService facts;
    private final AssistantLlmClient llm;
    private final Map<UUID, Instant> nextRequests = new HashMap<>();

    public AssistantService(AssistantFactsService facts, AssistantLlmClient llm) {
        this.facts = facts;
        this.llm = llm;
    }

    public AssistantResponse answer(UUID userId, AssistantRequest request) {
        var context = facts.build(userId, request);
        llm.requireConfigured();
        reserve(userId);
        return llm.answer(context, request);
    }

    private synchronized void reserve(UUID userId) {
        Instant now = Instant.now();
        nextRequests.entrySet().removeIf(entry -> !entry.getValue().isAfter(now));
        if (nextRequests.containsKey(userId) || nextRequests.size() >= 10_000) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Please wait 10 seconds between AI questions.");
        }
        nextRequests.put(userId, now.plusSeconds(10));
    }
}

package com.budgies.finance.assistant;

import java.time.Instant;
import java.util.List;

public record AssistantResponse(String title, String answer, List<Highlight> highlights,
                                List<String> suggestions, List<String> assumptions, Instant generatedAt) {
    public record Highlight(String label, String detail) {}
}

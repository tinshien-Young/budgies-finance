package com.budgies.finance.assistant;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record AssistantRequest(
        @NotBlank @Size(max = 500) String question,
        @NotNull @Pattern(regexp = "[A-Z]{3}", message = "Choose a three-letter currency code.") String currency,
        UUID goalId,
        UUID budgetId,
        @NotNull @Size(max = 6) List<@Valid Turn> history
) {
    public record Turn(
            @NotNull Role role,
            @NotBlank @Size(max = 1000) String content
    ) {}
    public enum Role { user, assistant }
}

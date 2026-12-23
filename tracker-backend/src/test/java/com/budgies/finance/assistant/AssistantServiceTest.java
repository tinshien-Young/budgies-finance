package com.budgies.finance.assistant;

import com.budgies.finance.api.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssistantServiceTest {

    @Mock AssistantFactsService factsService;
    @Mock AssistantLlmClient llm;

    private AssistantService service;
    private UUID userId;
    private AssistantRequest request;
    private AssistantFacts facts;

    @BeforeEach
    void setUp() {
        service = new AssistantService(factsService, llm);
        userId = UUID.randomUUID();
        request = new AssistantRequest("How am I doing?", "AUD", null, null, List.of());
        facts = new AssistantFacts("AUD", java.time.LocalDate.now(), java.time.LocalDate.now(), 0,
                java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, List.of(), 0, List.of(), List.of(), List.of());
    }

    @Test
    void checksFactsAndConfigurationBeforeReservingASlot() {
        when(factsService.build(userId, request)).thenReturn(facts);
        var expected = new AssistantResponse("Title", "Answer", List.of(), List.of(), List.of(), Instant.now());
        when(llm.answer(facts, request)).thenReturn(expected);

        var result = service.answer(userId, request);

        assertThat(result).isSameAs(expected);
        InOrder order = inOrder(factsService, llm);
        order.verify(factsService).build(userId, request);
        order.verify(llm).requireConfigured();
        order.verify(llm).answer(facts, request);
    }

    @Test
    void propagatesConfigurationErrorsWithoutReservingASlot() {
        when(factsService.build(userId, request)).thenReturn(facts);
        var configError = new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Ask Budgies is not configured yet.");
        org.mockito.Mockito.doThrow(configError).when(llm).requireConfigured();

        assertThatThrownBy(() -> service.answer(userId, request)).isSameAs(configError);

        // A second call must not be throttled by a slot that was never reserved.
        org.mockito.Mockito.doNothing().when(llm).requireConfigured();
        when(llm.answer(facts, request))
                .thenReturn(new AssistantResponse("Title", "Answer", List.of(), List.of(), List.of(), Instant.now()));
        assertThat(service.answer(userId, request)).isNotNull();
    }

    @Test
    void rejectsASecondRequestFromTheSameUserWithinTenSeconds() {
        when(factsService.build(userId, request)).thenReturn(facts);
        when(llm.answer(facts, request))
                .thenReturn(new AssistantResponse("Title", "Answer", List.of(), List.of(), List.of(), Instant.now()));

        service.answer(userId, request);

        assertThatThrownBy(() -> service.answer(userId, request))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
    }

    @Test
    void allowsARequestFromADifferentUserWhileAnotherIsThrottled() {
        UUID otherUserId = UUID.randomUUID();
        when(factsService.build(userId, request)).thenReturn(facts);
        when(factsService.build(otherUserId, request)).thenReturn(facts);
        when(llm.answer(facts, request))
                .thenReturn(new AssistantResponse("Title", "Answer", List.of(), List.of(), List.of(), Instant.now()));

        service.answer(userId, request);

        assertThat(service.answer(otherUserId, request)).isNotNull();
    }

    @Test
    void allowsARequestAgainOnceTheThrottleWindowHasExpired() {
        when(factsService.build(userId, request)).thenReturn(facts);
        when(llm.answer(facts, request))
                .thenReturn(new AssistantResponse("Title", "Answer", List.of(), List.of(), List.of(), Instant.now()));

        service.answer(userId, request);

        @SuppressWarnings("unchecked")
        Map<UUID, Instant> nextRequests = (Map<UUID, Instant>) ReflectionTestUtils.getField(service, "nextRequests");
        nextRequests.put(userId, Instant.now().minusSeconds(1));

        assertThat(service.answer(userId, request)).isNotNull();
    }
}

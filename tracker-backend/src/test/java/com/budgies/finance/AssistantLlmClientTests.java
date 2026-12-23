package com.budgies.finance;

import com.budgies.finance.api.ApiException;
import com.budgies.finance.assistant.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.*;

class AssistantLlmClientTests {
    private final String mockKey = java.util.UUID.randomUUID().toString();
    private HttpServer server;
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private final AtomicReference<String> sent = new AtomicReference<>();
    private final AtomicInteger calls = new AtomicInteger();
    private List<StubReply> replies = List.of();
    private String response;
    private int status = 200;
    private String base;

    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        base = "http://127.0.0.1:" + server.getAddress().getPort();
        server.createContext("/chat/completions", exchange -> {
            sent.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            int call = calls.getAndIncrement();
            StubReply reply = call < replies.size() ? replies.get(call) : new StubReply(status, response);
            byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(reply.status(), bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach void stop() { server.stop(0); }

    @Test void sendsFactsAsDataAndParsesStructuredAnswer() throws Exception {
        response = envelope("{\"inScope\":true,\"title\":\"Your goals\",\"answer\":\"Review the recorded goal.\",\"highlights\":[{\"label\":\"Synthetic goal\",\"detail\":\"10 remaining\"}],\"suggestions\":[],\"assumptions\":[\"Currency is assumed.\"]}", "stop");
        var answer = client(mockKey).answer(facts(), question());
        assertThat(answer.answer()).isEqualTo("Review the recorded goal.");
        assertThat(answer.highlights()).containsExactly(new AssistantResponse.Highlight("Synthetic goal", "10 remaining"));
        var payload = mapper.readTree(sent.get());
        assertThat(payload.path("response_format").path("json_schema").path("strict").asBoolean()).isTrue();
        var schema = payload.path("response_format").path("json_schema").path("schema");
        assertThat(schema.path("properties").path("inScope").path("type").asText()).isEqualTo("boolean");
        assertThat(schema.path("required")).contains(mapper.getNodeFactory().textNode("inScope"));
        assertThat(payload.path("reasoning_effort").isMissingNode()).isTrue();
        assertThat(payload.path("messages").path(1).path("content").asText()).contains("Synthetic goal", "How am I doing?");
        assertThat(sent.get()).doesNotContain(mockKey);
    }

    @Test void usesLowReasoningForDefaultGroqModel() throws Exception {
        response = envelope("{\"inScope\":true,\"title\":\"Your goals\",\"answer\":\"One goal is recorded.\",\"highlights\":[],\"suggestions\":[],\"assumptions\":[]}", "stop");
        new AssistantLlmClient(mapper, mockKey, base, "openai/gpt-oss-20b").answer(facts(), question());
        var payload = mapper.readTree(sent.get());
        assertThat(payload.path("reasoning_effort").asText()).isEqualTo("low");
        assertThat(payload.path("messages").path(1).path("content").asText()).contains("totalGoalCount");
    }

    @Test void handlesUnavailableAndMalformedProviderResponsesWithoutExposingRawBody() throws Exception {
        assertThatThrownBy(() -> client("").answer(facts(), question()))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        status = 429; response = "secret provider details";
        assertThatThrownBy(() -> client(mockKey).answer(facts(), question()))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(e.getMessage()).doesNotContain("secret");
                });
        status = 200;
        for (String content : List.of("{}", "not json", "{\"inScope\":true,\"title\":\"Oops\",\"answer\":123,\"highlights\":[],\"suggestions\":[],\"assumptions\":[]}")) {
            response = envelope(content, "stop");
            assertThatThrownBy(() -> client(mockKey).answer(facts(), question()))
                    .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
        }
    }

    @Test void retriesTemporaryFailuresAndInvalidResponsesOnce() throws Exception {
        String valid = envelope("{\"inScope\":true,\"title\":\"Your goals\",\"answer\":\"One synthetic goal.\",\"highlights\":[],\"suggestions\":[],\"assumptions\":[]}", "stop");
        replies = List.of(new StubReply(503, "{\"error\":{\"code\":\"overloaded\"}}"), new StubReply(200, valid));
        assertThat(client(mockKey).answer(facts(), question()).answer()).isEqualTo("One synthetic goal.");
        assertThat(calls.get()).isEqualTo(2);

        calls.set(0);
        replies = List.of(new StubReply(200, "malformed provider output"), new StubReply(200, valid));
        assertThat(client(mockKey).answer(facts(), question()).answer()).isEqualTo("One synthetic goal.");
        assertThat(calls.get()).isEqualTo(2);
    }

    @Test void rejectsPermanentProviderErrorsWithoutRetryOrLeakingDetails() {
        response = "{\"error\":{\"code\":\"private-provider-detail\",\"message\":\"secret provider details\"}}";
        status = 400;
        assertThatThrownBy(() -> client(mockKey).answer(facts(), question()))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY);
                    assertThat(e.getMessage()).doesNotContain("secret", "private-provider-detail");
                });
        assertThat(calls.get()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void redirectsOutOfScopeAnswersWithoutDisplayingGeneratedContent(boolean populated) throws Exception {
        String content = populated ? """
                {"inScope":false,"title":"Unrelated title","answer":"Unrelated answer",
                 "highlights":[{"label":"Unrelated label","detail":"Unrelated detail"}],
                 "suggestions":["Unrelated suggestion"],"assumptions":["Unrelated assumption"]}
                """ : """
                {"inScope":false,"title":"","answer":"","highlights":[],"suggestions":[],"assumptions":[]}
                """;
        response = envelope(content, "stop");

        var answer = client(mockKey).answer(facts(), question());

        assertThat(answer.title()).isEqualTo("Let's talk about your finances");
        assertThat(answer.answer()).isEqualTo("I can help with budgets, savings goals, spending, and personal finance. Try asking how to stay within your budget or save for a goal.");
        assertThat(answer.highlights()).isEmpty();
        assertThat(answer.suggestions()).isEmpty();
        assertThat(answer.assumptions()).isEmpty();
        assertThat(answer.generatedAt()).isNotNull();
        assertThat(calls.get()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\"inScope\":null,", "\"inScope\":\"true\",", "\"inScope\":\"false\",",
            "\"inScope\":1,", "\"inScope\":{},", "\"inScope\":[],"})
    void rejectsMissingOrNonBooleanScopeMetadata(String scopeField) throws Exception {
        response = envelope("{" + scopeField + "\"title\":\"Your goals\",\"answer\":\"One goal is recorded.\",\"highlights\":[],\"suggestions\":[],\"assumptions\":[]}", "stop");

        assertThatThrownBy(() -> client(mockKey).answer(facts(), question()))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY);
                    assertThat(e.getMessage()).doesNotContain("One goal is recorded.");
                });
        assertThat(calls.get()).isEqualTo(2);
    }

    private AssistantLlmClient client(String key) { return new AssistantLlmClient(mapper, key, base, "test-model"); }
    private AssistantRequest question() { return new AssistantRequest("How am I doing?", "AUD", null, null, List.of()); }
    private AssistantFacts facts() {
        return new AssistantFacts("AUD", LocalDate.now(), LocalDate.now().minusDays(89), 0,
                java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, List.of(), 1,
                List.of(new AssistantFacts.GoalSnapshot("Synthetic goal", java.math.BigDecimal.TEN,
                        java.math.BigDecimal.ZERO, java.math.BigDecimal.TEN, LocalDate.now().plusDays(7), 7,
                        new java.math.BigDecimal("1.43"), java.math.BigDecimal.TEN, "in_progress")),
                List.of(), List.of("No records."));
    }
    private String envelope(String content, String finish) throws Exception {
        return mapper.writeValueAsString(Map.of("choices", List.of(Map.of("finish_reason", finish, "message", Map.of("content", content)))));
    }
    private record StubReply(int status, String body) {}
}

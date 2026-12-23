package com.budgies.finance;

import com.budgies.finance.api.ApiException;
import com.budgies.finance.goal.planning.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.net.InetSocketAddress;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.*;

class GoalLlmClientTests {
    private final String mockKey = java.util.UUID.randomUUID().toString();
    private HttpServer server;
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private String base;
    private final AtomicReference<String> body = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private int responseStatus = 200;
    private String response;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        base = "http://127.0.0.1:" + server.getAddress().getPort();
        server.createContext("/chat/completions", exchange -> {
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            var bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(responseStatus, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach void stop() { server.stop(0); }

    @Test
    void sendsStructuredRequestAndParsesProviderResponse() throws Exception {
        response = envelope("{\"summary\":\"Try a regular savings schedule.\",\"suggestions\":[\"Review spending.\"],\"assumptions\":[\"Records may be incomplete.\"]}", "stop");
        var result = client(mockKey).generate(facts(), "Keep groceries unchanged");
        assertThat(result.summary()).contains("savings schedule");
        assertThat(authorization.get()).isEqualTo("Bearer " + mockKey);
        var payload = mapper.readTree(body.get());
        assertThat(payload.path("response_format").path("json_schema").path("strict").asBoolean()).isTrue();
        assertThat(payload.path("messages").path(1).path("content").asText()).contains("Keep groceries unchanged");
        assertThat(body.get()).doesNotContain(mockKey);
    }

    @Test
    void rejectsMissingKeyWithoutNetworkCall() {
        assertThatThrownBy(() -> client("").generate(facts(), ""))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        assertThat(body.get()).isNull();
    }

    @Test
    void sanitizesProviderErrorsAndHandlesRateLimits() {
        responseStatus = 429;
        response = "Secret provider body with key and account data";
        assertThatThrownBy(() -> client(mockKey).generate(facts(), ""))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(e.getMessage()).doesNotContain("Secret", mockKey);
                    assertThat(e.getCause()).isNull();
                });
        responseStatus = 401;
        assertThatThrownBy(() -> client(mockKey).generate(facts(), ""))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    void rejectsInvalidAndTruncatedPlans() throws Exception {
        for (String content : List.of("not json", "null", "{}", "{\"summary\":42,\"suggestions\":[],\"assumptions\":[]}")) {
            response = envelope(content, "stop");
            assertThatThrownBy(() -> client(mockKey).generate(facts(), ""))
                    .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
        }
        response = envelope("{}", "length");
        assertThatThrownBy(() -> client(mockKey).generate(facts(), "")).isInstanceOf(ApiException.class);
    }

    private GoalLlmClient client(String key) { return new GoalLlmClient(mapper, key, base, "test-model"); }
    private String envelope(String content, String finish) throws Exception {
        return mapper.writeValueAsString(Map.of("choices", List.of(Map.of("finish_reason", finish, "message", Map.of("content", content)))));
    }
    private GoalPlanContext facts() {
        return new GoalPlanContext("AUD", BigDecimal.TEN, LocalDate.now().plusDays(7), 7, BigDecimal.TEN,
                LocalDate.now().minusDays(89), LocalDate.now(), 0, BigDecimal.ZERO, BigDecimal.ZERO, List.of(), List.of("No records."));
    }
}

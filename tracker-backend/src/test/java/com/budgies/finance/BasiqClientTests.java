package com.budgies.finance;

import com.budgies.finance.api.ApiException;
import com.budgies.finance.banking.model.BankConnectionStatus;
import com.budgies.finance.banking.provider.BankAuthLink;
import com.budgies.finance.banking.provider.BankSnapshot;
import com.budgies.finance.banking.provider.BasiqClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Same approach as AssistantLlmClientTests/GoalLlmClientTests: BasiqClient builds its own
// java.net.http.HttpClient internally, so a local HttpServer stands in for the Basiq API
// instead of mocking the transport.
class BasiqClientTests {
    private final String mockKey = java.util.UUID.randomUUID().toString();
    private final String mockToken = java.util.UUID.randomUUID().toString();
    private final String refreshedToken = java.util.UUID.randomUUID().toString();

    private HttpServer server;
    private String base;
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private final Deque<StubReply> replies = new ArrayDeque<>();
    private final List<RecordedRequest> requests = new CopyOnWriteArrayList<>();

    private record StubReply(int status, String body) {
    }

    private record RecordedRequest(String method, String path, String query, String body, String authorization) {
    }

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        base = "http://127.0.0.1:" + server.getAddress().getPort();
        server.createContext("/", exchange -> {
            String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requests.add(new RecordedRequest(
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(),
                    exchange.getRequestURI().getQuery(),
                    requestBody,
                    exchange.getRequestHeaders().getFirst("Authorization")));
            StubReply reply = replies.isEmpty() ? new StubReply(500, "{}") : replies.poll();
            byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(reply.status(), bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private BasiqClient client(String apiKey) {
        return new BasiqClient(mapper, apiKey, base, "3.0");
    }

    private BasiqClient client(String apiKey, String baseUrl) {
        return new BasiqClient(mapper, apiKey, baseUrl, "3.0");
    }

    private void enqueue(int status, String body) {
        replies.add(new StubReply(status, body));
    }

    private void enqueueToken() {
        enqueue(200, "{\"access_token\":\"" + mockToken + "\",\"expires_in\":3600}");
    }

    @Test
    void requireConfiguredRejectsABlankApiKey() {
        assertThatThrownBy(() -> client("").requireConfigured())
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        assertThat(requests).isEmpty();
    }

    @Test
    void requireConfiguredRejectsANonHttpsNonLocalBaseUrl() {
        assertThatThrownBy(() -> client(mockKey, "http://example.com").requireConfigured())
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    void requireConfiguredAcceptsALocalHttpBaseUrl() {
        client(mockKey, base).requireConfigured();
    }

    @Test
    void providerNameIsBasiq() {
        assertThat(client(mockKey).providerName()).isEqualTo("basiq");
    }

    @Test
    void createUserPostsTheEmailAndReturnsTheExternalId() {
        enqueueToken();
        enqueue(201, "{\"id\":\"ext-user-1\"}");

        String externalId = client(mockKey).createUser("person@example.test");

        assertThat(externalId).isEqualTo("ext-user-1");
        RecordedRequest createRequest = requests.get(1);
        assertThat(createRequest.path()).isEqualTo("/users");
        assertThat(createRequest.body()).contains("person@example.test");
        assertThat(createRequest.authorization()).isEqualTo("Bearer " + mockToken);
    }

    @Test
    void createUserRejectsAMalformedExternalId() {
        enqueueToken();
        enqueue(201, "{\"id\":\"has a space\"}");

        assertThatThrownBy(() -> client(mockKey).createUser("person@example.test"))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void createAuthLinkReturnsTheUrlAndParsesAnInstantExpiry() {
        enqueueToken();
        enqueue(201, "{\"links\":{\"public\":\"https://provider.example/auth\"},\"expiresAt\":\"2026-01-01T00:00:00Z\"}");

        BankAuthLink link = client(mockKey).createAuthLink("ext-1", "0400000000");

        assertThat(link.url()).isEqualTo("https://provider.example/auth");
        assertThat(link.expiresAt()).isEqualTo(Instant.parse("2026-01-01T00:00:00Z"));
    }

    @Test
    void createAuthLinkParsesAnOffsetDateTimeExpiryAsAFallback() {
        enqueueToken();
        enqueue(201, "{\"links\":{\"public\":\"https://provider.example/auth\"},\"expiresAt\":\"2026-01-01T00:00:00+10:00\"}");

        BankAuthLink link = client(mockKey).createAuthLink("ext-1", "0400000000");

        assertThat(link.expiresAt()).isEqualTo(Instant.parse("2025-12-31T14:00:00Z"));
    }

    @Test
    void createAuthLinkRejectsANonHttpsPublicUrl() {
        enqueueToken();
        enqueue(201, "{\"links\":{\"public\":\"http://insecure.example/auth\"},\"expiresAt\":\"2026-01-01T00:00:00Z\"}");

        assertThatThrownBy(() -> client(mockKey).createAuthLink("ext-1", "0400000000"))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void createAuthLinkMapsA400ToABadRequestSpecificallyForThatOperation() {
        enqueueToken();
        enqueue(400, "{\"correlationId\":\"abc123\"}");

        assertThatThrownBy(() -> client(mockKey).createAuthLink("ext-1", "not-a-number"))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void fetchSnapshotReturnsConnectedAccountsAndTransactions() {
        enqueueToken();
        enqueue(200, "{\"data\":[{\"status\":\"active\"}]}");
        enqueue(200, "{\"data\":[{\"id\":\"acc-1\",\"name\":\"Everyday\",\"institution\":\"Big Bank\",\"balance\":\"150.00\",\"currency\":\"AUD\"}]}");
        enqueue(200, "{\"data\":[{\"id\":\"txn-1\",\"account\":\"acc-1\",\"amount\":\"-20.00\",\"description\":\"Coffee\"," +
                "\"postDate\":\"2026-01-05T00:00:00Z\",\"status\":\"posted\"}],\"links\":{}}");

        BankSnapshot snapshot = client(mockKey).fetchSnapshot("ext-user-1");

        assertThat(snapshot.status()).isEqualTo(BankConnectionStatus.CONNECTED);
        assertThat(snapshot.accounts()).hasSize(1);
        assertThat(snapshot.accounts().get(0).externalId()).isEqualTo("acc-1");
        assertThat(snapshot.accounts().get(0).balance()).isEqualByComparingTo("150.00");
        assertThat(snapshot.transactions()).hasSize(1);
        assertThat(snapshot.transactions().get(0).amount()).isEqualByComparingTo("-20.00");
        assertThat(snapshot.ignoredRecords()).isZero();
    }

    @Test
    void fetchSnapshotReportsAwaitingConsentWhenNoConnectionIsActiveOrInvalid() {
        enqueueToken();
        enqueue(200, "{\"data\":[{\"status\":\"pending\"}]}");
        enqueue(200, "{\"data\":[]}");
        enqueue(200, "{\"data\":[],\"links\":{}}");

        BankSnapshot snapshot = client(mockKey).fetchSnapshot("ext-user-1");

        assertThat(snapshot.status()).isEqualTo(BankConnectionStatus.AWAITING_CONSENT);
    }

    @Test
    void fetchSnapshotReportsErrorWhenAConnectionIsInvalid() {
        enqueueToken();
        enqueue(200, "{\"data\":[{\"status\":\"invalid\"}]}");
        enqueue(200, "{\"data\":[]}");
        enqueue(200, "{\"data\":[],\"links\":{}}");

        BankSnapshot snapshot = client(mockKey).fetchSnapshot("ext-user-1");

        assertThat(snapshot.status()).isEqualTo(BankConnectionStatus.ERROR);
    }

    @Test
    void fetchSnapshotDefaultsMissingCurrencyAndInstitutionAndIgnoresAMalformedAccount() {
        enqueueToken();
        enqueue(200, "{\"data\":[]}");
        enqueue(200, "{\"data\":[" +
                "{\"id\":\"acc-1\"}," +
                "{\"displayName\":\"No id here\"}" +
                "]}");
        enqueue(200, "{\"data\":[],\"links\":{}}");

        BankSnapshot snapshot = client(mockKey).fetchSnapshot("ext-user-1");

        assertThat(snapshot.accounts()).hasSize(1);
        assertThat(snapshot.accounts().get(0).name()).isEqualTo("Bank account");
        assertThat(snapshot.accounts().get(0).institutionId()).isEqualTo("Unknown institution");
        assertThat(snapshot.accounts().get(0).currency()).isEqualTo("AUD");
        assertThat(snapshot.ignoredRecords()).isEqualTo(1);
    }

    @Test
    void fetchSnapshotIgnoresTransactionsWithZeroAmountOrNoDate() {
        enqueueToken();
        enqueue(200, "{\"data\":[]}");
        enqueue(200, "{\"data\":[]}");
        enqueue(200, "{\"data\":[" +
                "{\"id\":\"txn-zero\",\"account\":\"acc-1\",\"amount\":\"0.00\",\"postDate\":\"2026-01-01T00:00:00Z\"}," +
                "{\"id\":\"txn-no-date\",\"account\":\"acc-1\",\"amount\":\"-5.00\"}" +
                "],\"links\":{}}");

        BankSnapshot snapshot = client(mockKey).fetchSnapshot("ext-user-1");

        assertThat(snapshot.transactions()).isEmpty();
        assertThat(snapshot.ignoredRecords()).isEqualTo(2);
    }

    @Test
    void fetchSnapshotFollowsPaginationAcrossMultiplePages() {
        enqueueToken();
        enqueue(200, "{\"data\":[]}");
        enqueue(200, "{\"data\":[]}");
        enqueue(200, "{\"data\":[{\"id\":\"txn-1\",\"account\":\"acc-1\",\"amount\":\"-1.00\",\"postDate\":\"2026-01-01T00:00:00Z\"}]," +
                "\"links\":{\"next\":\"" + base + "/users/ext-user-1/transactions?cursor=2\"}}");
        enqueue(200, "{\"data\":[{\"id\":\"txn-2\",\"account\":\"acc-1\",\"amount\":\"-2.00\",\"postDate\":\"2026-01-02T00:00:00Z\"}],\"links\":{}}");

        BankSnapshot snapshot = client(mockKey).fetchSnapshot("ext-user-1");

        assertThat(snapshot.transactions()).hasSize(2);
        assertThat(snapshot.transactions().stream().map(t -> t.externalId())).containsExactly("txn-1", "txn-2");
    }

    @Test
    void fetchSnapshotRejectsANextLinkThatRevisitsAnAlreadySeenPage() {
        enqueueToken();
        enqueue(200, "{\"data\":[]}");
        enqueue(200, "{\"data\":[]}");
        // The very first transactions request always uses "?limit=500" - loop back to that exact page.
        enqueue(200, "{\"data\":[],\"links\":{\"next\":\"" + base + "/users/ext-user-1/transactions?limit=500\"}}");

        assertThatThrownBy(() -> client(mockKey).fetchSnapshot("ext-user-1"))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void fetchSnapshotRejectsANextLinkToADifferentPath() {
        enqueueToken();
        enqueue(200, "{\"data\":[]}");
        enqueue(200, "{\"data\":[]}");
        enqueue(200, "{\"data\":[],\"links\":{\"next\":\"" + base + "/users/someone-else/transactions\"}}");

        assertThatThrownBy(() -> client(mockKey).fetchSnapshot("ext-user-1"))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @ParameterizedTest
    @ValueSource(ints = {204, 404})
    void deleteUserAcceptsNoContentOrNotFound(int status) {
        enqueueToken();
        enqueue(status, "");

        client(mockKey).deleteUser("ext-user-1");

        assertThat(requests.get(1).method()).isEqualTo("DELETE");
    }

    @Test
    void refreshesTheTokenAndRetriesOnceWhenTheFirstAttemptIsUnauthorized() {
        enqueueToken();
        enqueue(401, "{}");
        enqueue(200, "{\"access_token\":\"" + refreshedToken + "\",\"expires_in\":3600}");
        enqueue(204, "");

        client(mockKey).deleteUser("ext-user-1");

        assertThat(requests).hasSize(4);
        assertThat(requests.get(3).authorization()).isEqualTo("Bearer " + refreshedToken);
    }

    @Test
    void rejectsTheRequestWhenBothAttemptsAreUnauthorized() {
        enqueueToken();
        enqueue(401, "{}");
        enqueueToken();
        enqueue(401, "{}");

        assertThatThrownBy(() -> client(mockKey).deleteUser("ext-user-1"))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    void reusesACachedTokenAcrossMultipleCalls() {
        enqueueToken();
        enqueue(204, "");
        enqueue(204, "");

        BasiqClient client = client(mockKey);
        client.deleteUser("ext-user-1");
        client.deleteUser("ext-user-2");

        assertThat(requests).hasSize(3);
        assertThat(requests.get(0).path()).isEqualTo("/token");
    }

    @Test
    void mapsATooManyRequestsStatusToTooManyRequests() {
        enqueueToken();
        enqueue(429, "{}");

        assertThatThrownBy(() -> client(mockKey).deleteUser("ext-user-1"))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
    }

    @Test
    void mapsAnUnmappedStatusToTheGenericBadGatewayFallback() {
        enqueueToken();
        enqueue(405, "{}");

        assertThatThrownBy(() -> client(mockKey).createUser("person@example.test"))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void mapsANotFoundToAConflictWhenTheOperationDoesNotExpectIt() {
        enqueueToken();
        enqueue(404, "{}");

        // fetchSnapshot's connection lookup only expects 200, unlike deleteUser which treats 404 as already-gone.
        assertThatThrownBy(() -> client(mockKey).fetchSnapshot("ext-user-1"))
                .isInstanceOf(ApiException.class)
                .satisfies(e -> assertThat(((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }
}

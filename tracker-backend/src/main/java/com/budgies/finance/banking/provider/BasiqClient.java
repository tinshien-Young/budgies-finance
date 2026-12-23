package com.budgies.finance.banking.provider;

import com.budgies.finance.api.ApiException;
import com.budgies.finance.banking.model.BankConnectionStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class BasiqClient implements BankDataProvider {

    private static final Logger LOG = LoggerFactory.getLogger(BasiqClient.class);
    private static final String PROVIDER = "basiq";
    private static final int MAX_RESPONSE_LENGTH = 5_000_000;
    private static final int MAX_TRANSACTION_PAGES = 100;

    private final ObjectMapper mapper;
    private final String apiKey;
    private final String baseUrl;
    private final String apiVersion;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final Object tokenLock = new Object();

    private volatile CachedToken cachedToken;

    public BasiqClient(
            ObjectMapper mapper,
            @Value("${app.banking.basiq.api-key:}") String apiKey,
            @Value("${app.banking.basiq.base-url:https://au-api.basiq.io}") String baseUrl,
            @Value("${app.banking.basiq.version:3.0}") String apiVersion
    ) {
        this.mapper = mapper;
        this.apiKey = apiKey.trim();
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.apiVersion = apiVersion;
    }

    @Override
    public String providerName() {
        return PROVIDER;
    }

    @Override
    public void requireConfigured() {
        if (apiKey.isBlank()) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Bank connection is not configured. Add a Basiq API key to the backend."
            );
        }
        configuredBaseUri();
    }

    @Override
    public String createUser(String email) {
        JsonNode response = authorizedJson(
                "POST",
                providerUri("/users"),
                Map.of("email", email),
                Set.of(201),
                "create-user"
        );
        String externalUserId = responseText(response.path("id"), 255);
        if (!externalUserId.matches("[A-Za-z0-9_-]{1,255}")) {
            throw invalidProviderResponse();
        }
        return externalUserId;
    }

    @Override
    public BankAuthLink createAuthLink(String externalUserId, String mobile) {
        JsonNode response = authorizedJson(
                "POST",
                providerUri("/users/" + safePathIdentifier(externalUserId) + "/auth_link"),
                Map.of("mobile", mobile),
                Set.of(201),
                "create-auth-link"
        );
        String publicUrl = responseText(response.path("links").path("public"), 2_048);
        URI publicUri;
        try {
            publicUri = URI.create(publicUrl);
        } catch (IllegalArgumentException exception) {
            throw invalidProviderResponse();
        }
        if (!"https".equalsIgnoreCase(publicUri.getScheme()) || publicUri.getHost() == null) {
            throw invalidProviderResponse();
        }
        return new BankAuthLink(publicUri.toString(), parseInstant(responseText(response.path("expiresAt"), 100)));
    }

    @Override
    public BankSnapshot fetchSnapshot(String externalUserId) {
        String safeUserId = safePathIdentifier(externalUserId);
        JsonNode connections = authorizedJson(
                "GET",
                providerUri("/users/" + safeUserId + "/connections"),
                null,
                Set.of(200),
                "list-connections"
        );
        BankConnectionStatus status = connectionStatus(connections.path("data"));

        JsonNode accountsResponse = authorizedJson(
                "GET",
                providerUri("/users/" + safeUserId + "/accounts"),
                null,
                Set.of(200),
                "list-accounts"
        );
        ParseResult<BankProviderAccount> accounts = parseAccounts(accountsResponse.path("data"));
        ParseResult<BankProviderTransaction> transactions = fetchTransactions(safeUserId);

        return new BankSnapshot(
                status,
                List.copyOf(accounts.items()),
                List.copyOf(transactions.items()),
                accounts.ignored() + transactions.ignored()
        );
    }

    @Override
    public void deleteUser(String externalUserId) {
        authorizedJson(
                "DELETE",
                providerUri("/users/" + safePathIdentifier(externalUserId)),
                null,
                Set.of(204, 404),
                "delete-user"
        );
    }

    private ParseResult<BankProviderTransaction> fetchTransactions(String safeUserId) {
        URI next = providerUri("/users/" + safeUserId + "/transactions?limit=500");
        Set<URI> visited = new HashSet<>();
        List<BankProviderTransaction> transactions = new ArrayList<>();
        int ignored = 0;

        for (int page = 0; next != null && page < MAX_TRANSACTION_PAGES; page++) {
            if (!visited.add(next)) {
                throw invalidProviderResponse();
            }
            JsonNode response = authorizedJson(
                    "GET",
                    next,
                    null,
                    Set.of(200),
                    "list-transactions"
            );
            ParseResult<BankProviderTransaction> parsed = parseTransactions(response.path("data"));
            transactions.addAll(parsed.items());
            ignored += parsed.ignored();

            String nextLink = optionalText(response.path("links").path("next"), 2_048);
            next = nextLink == null ? null : validatedNextPage(nextLink, safeUserId);
        }
        if (next != null) {
            throw invalidProviderResponse();
        }
        return new ParseResult<>(transactions, ignored);
    }

    private ParseResult<BankProviderAccount> parseAccounts(JsonNode data) {
        if (!data.isArray()) {
            throw invalidProviderResponse();
        }
        List<BankProviderAccount> accounts = new ArrayList<>();
        int ignored = 0;
        for (JsonNode item : data) {
            try {
                String id = requiredIdentifier(item.path("id"));
                String displayName = firstNonBlank(
                        optionalText(item.path("name"), 100),
                        optionalText(item.path("displayName"), 100),
                        optionalText(item.path("class").path("product"), 100),
                        "Bank account"
                );
                String institution = firstNonBlank(
                        optionalText(item.path("institution"), 150),
                        "Unknown institution"
                );
                BigDecimal balance = optionalMoney(item.path("balance"));
                String currency = optionalText(item.path("currency"), 3);
                if (currency == null || !currency.matches("[A-Za-z]{3}")) {
                    currency = "AUD";
                }
                accounts.add(new BankProviderAccount(
                        id,
                        displayName,
                        institution,
                        balance,
                        currency.toUpperCase(Locale.ROOT)
                ));
            } catch (ProviderRecordException exception) {
                ignored++;
            }
        }
        return new ParseResult<>(accounts, ignored);
    }

    private ParseResult<BankProviderTransaction> parseTransactions(JsonNode data) {
        if (!data.isArray()) {
            throw invalidProviderResponse();
        }
        List<BankProviderTransaction> transactions = new ArrayList<>();
        int ignored = 0;
        for (JsonNode item : data) {
            try {
                String id = requiredIdentifier(item.path("id"));
                String accountId = requiredIdentifier(item.path("account"));
                BigDecimal amount = requiredMoney(item.path("amount"));
                if (amount.signum() == 0) {
                    throw new ProviderRecordException();
                }
                String description = firstNonBlank(
                        optionalText(item.path("description"), 2_000),
                        optionalText(item.path("reference"), 2_000),
                        "Bank transaction"
                );
                String providerStatus = optionalText(item.path("status"), 20);
                String status = "pending".equalsIgnoreCase(providerStatus) ? "pending" : "posted";
                String rawDate = firstNonBlank(
                        optionalText(item.path("postDate"), 100),
                        optionalText(item.path("transactionDate"), 100)
                );
                if (rawDate == null) {
                    throw new ProviderRecordException();
                }
                JsonNode anzsic = item.path("enrich").path("category").path("anzsic");
                String transactionClass = optionalMetadataText(item.path("class"));
                String categoryName = firstNonBlank(
                        optionalMetadataText(anzsic.path("class").path("title")),
                        optionalMetadataText(anzsic.path("group").path("title")),
                        optionalMetadataText(item.path("subClass").path("title")),
                        optionalMetadataText(anzsic.path("subdivision").path("title")),
                        optionalMetadataText(anzsic.path("division").path("title"))
                );
                String categoryGroup = firstNonBlank(
                        optionalMetadataText(anzsic.path("division").path("title")),
                        optionalMetadataText(anzsic.path("subdivision").path("title")),
                        optionalMetadataText(anzsic.path("group").path("title"))
                );
                transactions.add(new BankProviderTransaction(
                        id,
                        accountId,
                        amount,
                        description,
                        parseDate(rawDate),
                        status,
                        transactionClass,
                        categoryName,
                        categoryGroup
                ));
            } catch (ProviderRecordException exception) {
                ignored++;
            }
        }
        return new ParseResult<>(transactions, ignored);
    }

    private BankConnectionStatus connectionStatus(JsonNode data) {
        if (!data.isArray()) {
            throw invalidProviderResponse();
        }
        boolean active = false;
        boolean invalid = false;
        for (JsonNode connection : data) {
            String status = connection.path("status").asText("").toLowerCase(Locale.ROOT);
            active |= "active".equals(status);
            invalid |= "invalid".equals(status);
        }
        if (active) {
            return BankConnectionStatus.CONNECTED;
        }
        return invalid ? BankConnectionStatus.ERROR : BankConnectionStatus.AWAITING_CONSENT;
    }

    private JsonNode authorizedJson(
            String method,
            URI uri,
            Object body,
            Set<Integer> expectedStatuses,
            String operation
    ) {
        requireConfigured();
        for (int attempt = 0; attempt < 2; attempt++) {
            String token = serverToken();
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + token)
                    .header("Accept", "application/json")
                    .header("basiq-version", apiVersion);
            if (body == null) {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                builder.header("Content-Type", "application/json")
                        .method(method, jsonBody(body));
            }

            HttpResponse<String> response = send(builder.build(), operation);
            if (response.statusCode() == 401 && attempt == 0) {
                cachedToken = null;
                continue;
            }
            if (!expectedStatuses.contains(response.statusCode())) {
                throw providerError(response.statusCode(), operation, response.body());
            }
            if (response.statusCode() == 204 || response.body().isBlank()) {
                return mapper.createObjectNode();
            }
            return parseJson(response.body());
        }
        throw new ApiException(HttpStatus.BAD_GATEWAY, "The bank data provider could not complete the request.");
    }

    private String serverToken() {
        CachedToken current = cachedToken;
        if (current != null && current.expiresAt().isAfter(Instant.now())) {
            return current.value();
        }
        synchronized (tokenLock) {
            current = cachedToken;
            if (current != null && current.expiresAt().isAfter(Instant.now())) {
                return current.value();
            }
            requireConfigured();
            HttpRequest request = HttpRequest.newBuilder(providerUri("/token"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Basic " + apiKey)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .header("Accept", "application/json")
                    .header("basiq-version", apiVersion)
                    .POST(HttpRequest.BodyPublishers.ofString("scope=SERVER_ACCESS"))
                    .build();
            HttpResponse<String> response = send(request, "token");
            if (response.statusCode() != 200) {
                throw providerError(response.statusCode(), "token", response.body());
            }
            JsonNode payload = parseJson(response.body());
            String value = responseText(payload.path("access_token"), 20_000);
            long expiresIn = payload.path("expires_in").asLong(3_600);
            long usableSeconds = Math.max(30, Math.min(expiresIn, 3_600) - 60);
            cachedToken = new CachedToken(value, Instant.now().plusSeconds(usableSeconds));
            return value;
        }
    }

    private HttpResponse<String> send(HttpRequest request, String operation) {
        try {
            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );
            if (response.body().length() > MAX_RESPONSE_LENGTH) {
                throw invalidProviderResponse();
            }
            return response;
        } catch (HttpTimeoutException exception) {
            throw new ApiException(HttpStatus.GATEWAY_TIMEOUT, "The bank data provider took too long to respond.");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The bank connection request was interrupted.");
        } catch (IOException exception) {
            LOG.warn("Bank provider transport failed: provider={}, operation={}, type={}",
                    PROVIDER, operation, exception.getClass().getSimpleName());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Could not connect to the bank data provider.");
        }
    }

    private HttpRequest.BodyPublisher jsonBody(Object body) {
        try {
            return HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body));
        } catch (IOException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not prepare the bank connection request.");
        }
    }

    private JsonNode parseJson(String body) {
        try {
            JsonNode value = mapper.readTree(body);
            if (value == null || !value.isObject()) {
                throw invalidProviderResponse();
            }
            return value;
        } catch (IOException exception) {
            throw invalidProviderResponse();
        }
    }

    private ApiException providerError(int status, String operation, String body) {
        String correlationId = "unavailable";
        try {
            correlationId = safeLogToken(mapper.readTree(body).path("correlationId").asText());
        } catch (Exception ignored) {
        }
        LOG.warn("Bank provider rejected request: provider={}, operation={}, status={}, correlationId={}",
                PROVIDER, operation, status, correlationId);

        if (status == 400 && "create-auth-link".equals(operation)) {
            return new ApiException(HttpStatus.BAD_REQUEST, "The bank data provider rejected that mobile number.");
        }
        if (status == 401 || status == 403) {
            return new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "The bank data provider rejected the backend configuration."
            );
        }
        if (status == 429) {
            return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many bank connection requests. Try again later.");
        }
        if (status == 404) {
            return new ApiException(HttpStatus.CONFLICT, "The bank connection no longer exists at the provider.");
        }
        return new ApiException(HttpStatus.BAD_GATEWAY, "The bank data provider could not complete the request.");
    }

    private URI configuredBaseUri() {
        URI uri;
        try {
            uri = URI.create(baseUrl);
        } catch (IllegalArgumentException exception) {
            throw invalidConfiguration();
        }
        boolean secure = "https".equalsIgnoreCase(uri.getScheme());
        boolean localHttp = "http".equalsIgnoreCase(uri.getScheme()) && isLocalHost(uri.getHost());
        if ((!secure && !localHttp) || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null) {
            throw invalidConfiguration();
        }
        return uri;
    }

    private URI providerUri(String pathAndQuery) {
        URI base = configuredBaseUri();
        try {
            return URI.create(baseUrl + (pathAndQuery.startsWith("/") ? pathAndQuery : "/" + pathAndQuery));
        } catch (IllegalArgumentException exception) {
            throw invalidConfiguration();
        }
    }

    private URI validatedNextPage(String link, String safeUserId) {
        URI base = configuredBaseUri();
        URI candidate;
        try {
            candidate = base.resolve(link);
        } catch (IllegalArgumentException exception) {
            throw invalidProviderResponse();
        }
        if (!sameOrigin(base, candidate)
                || !candidate.getPath().equals("/users/" + safeUserId + "/transactions")) {
            throw invalidProviderResponse();
        }
        return candidate;
    }

    private boolean sameOrigin(URI left, URI right) {
        return left.getScheme().equalsIgnoreCase(right.getScheme())
                && left.getHost().equalsIgnoreCase(right.getHost())
                && effectivePort(left) == effectivePort(right)
                && right.getUserInfo() == null
                && right.getFragment() == null;
    }

    private int effectivePort(URI uri) {
        if (uri.getPort() >= 0) {
            return uri.getPort();
        }
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    private boolean isLocalHost(String host) {
        return host != null && List.of("localhost", "127.0.0.1", "::1", "[::1]").contains(host);
    }

    private String safePathIdentifier(String value) {
        if (value == null || !value.matches("[A-Za-z0-9_-]{1,255}")) {
            throw invalidProviderResponse();
        }
        return value;
    }

    private String requiredIdentifier(JsonNode node) {
        String value = requiredText(node, 255);
        if (value.chars().anyMatch(Character::isISOControl)) {
            throw new ProviderRecordException();
        }
        return value;
    }

    private String requiredText(JsonNode node, int maxLength) {
        String value = optionalText(node, maxLength);
        if (value == null) {
            throw new ProviderRecordException();
        }
        return value;
    }

    private String responseText(JsonNode node, int maxLength) {
        try {
            return requiredText(node, maxLength);
        } catch (ProviderRecordException exception) {
            throw invalidProviderResponse();
        }
    }

    private String optionalText(JsonNode node, int maxLength) {
        if (!node.isTextual() || node.asText().isBlank()) {
            return null;
        }
        String value = node.asText().trim();
        if (value.length() > maxLength) {
            throw new ProviderRecordException();
        }
        return value;
    }

    private String optionalMetadataText(JsonNode node) {
        if (!node.isTextual() || node.asText().isBlank()) {
            return null;
        }
        String value = node.asText().trim();
        return value.length() <= 500 ? value : value.substring(0, 500);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private BigDecimal optionalMoney(JsonNode node) {
        if (node.isNull() || node.isMissingNode() || node.asText().isBlank()) {
            return null;
        }
        return requiredMoney(node);
    }

    private BigDecimal requiredMoney(JsonNode node) {
        try {
            BigDecimal value = new BigDecimal(node.asText()).setScale(2, RoundingMode.HALF_UP);
            if (value.precision() > 14) {
                throw new ProviderRecordException();
            }
            return value;
        } catch (NumberFormatException exception) {
            throw new ProviderRecordException();
        }
    }

    private LocalDate parseDate(String value) {
        try {
            return Instant.parse(value).atOffset(java.time.ZoneOffset.UTC).toLocalDate();
        } catch (DateTimeParseException ignored) {
        }
        try {
            return OffsetDateTime.parse(value).toLocalDate();
        } catch (DateTimeParseException ignored) {
        }
        try {
            return LocalDate.parse(value.length() >= 10 ? value.substring(0, 10) : value);
        } catch (DateTimeParseException exception) {
            throw new ProviderRecordException();
        }
    }

    private Instant parseInstant(String value) {
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException ignored) {
        }
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException exception) {
            throw invalidProviderResponse();
        }
    }

    private String safeLogToken(String value) {
        return value != null && value.matches("[A-Za-z0-9_-]{1,64}") ? value : "unavailable";
    }

    private ApiException invalidConfiguration() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Bank provider configuration is invalid.");
    }

    private ApiException invalidProviderResponse() {
        return new ApiException(HttpStatus.BAD_GATEWAY, "The bank data provider returned an invalid response.");
    }

    private record CachedToken(String value, Instant expiresAt) {
    }

    private record ParseResult<T>(List<T> items, int ignored) {
    }

    private static final class ProviderRecordException extends RuntimeException {
    }
}

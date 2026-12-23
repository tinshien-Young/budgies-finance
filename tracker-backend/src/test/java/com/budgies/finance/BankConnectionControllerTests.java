package com.budgies.finance;

import com.budgies.finance.account.model.Account;
import com.budgies.finance.account.model.AccountType;
import com.budgies.finance.account.repository.AccountRepository;
import com.budgies.finance.api.ApiException;
import com.budgies.finance.banking.provider.BasiqClient;
import com.budgies.finance.banking.repository.BankConnectionRepository;
import com.budgies.finance.category.model.Category;
import com.budgies.finance.category.repository.CategoryRepository;
import com.budgies.finance.transaction.model.FinancialTransaction;
import com.budgies.finance.transaction.model.TransactionSource;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import com.budgies.finance.auth.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BankConnectionControllerTests {

    private static final List<CapturedRequest> PROVIDER_REQUESTS =
            Collections.synchronizedList(new ArrayList<>());
    private static final HttpServer PROVIDER_SERVER = startProviderServer();
    private static final String PROVIDER_BASE_URL =
            "http://127.0.0.1:" + PROVIDER_SERVER.getAddress().getPort();
    private static volatile boolean includePendingTransaction = true;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BankConnectionRepository connectionRepository;

    @Autowired
    private FinancialTransactionRepository transactionRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @DynamicPropertySource
    static void providerProperties(DynamicPropertyRegistry registry) {
        String mockKey = UUID.randomUUID().toString();
        registry.add("app.banking.basiq.api-key", () -> mockKey);
        registry.add("app.banking.basiq.base-url", () -> PROVIDER_BASE_URL);
        registry.add("app.banking.basiq.version", () -> "3.0");
    }

    @BeforeEach
    void clearData() {
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
        connectionRepository.deleteAll();
        categoryRepository.deleteAll(categoryRepository.findByDefaultCategoryFalse());
        userRepository.deleteAll();
        PROVIDER_REQUESTS.clear();
        includePendingTransaction = true;
    }

    @AfterAll
    static void stopProviderServer() {
        PROVIDER_SERVER.stop(0);
    }

    @Test
    void requiresAuthenticationForEveryBankConnectionMethod() throws Exception {
        UUID connectionId = UUID.randomUUID();

        mockMvc.perform(get("/api/bank-connections"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/bank-connections/link")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mobile\":\"+61412345678\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/bank-connections/{connectionId}/sync", connectionId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/bank-connections/{connectionId}", connectionId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validatesMobileBeforeCallingProvider() throws Exception {
        MockHttpSession session = register("mobile@example.com");

        mockMvc.perform(post("/api/bank-connections/link")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mobile\":\"0412 345 678\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Mobile number must use E.164 international format."
                ));

        assertThat(PROVIDER_REQUESTS).isEmpty();
        assertThat(connectionRepository.count()).isZero();
    }

    @Test
    void linksSyncsIdempotentlyAndDisconnectsBankData() throws Exception {
        MockHttpSession session = register("bank-owner@example.com");
        UUID userId = userRepository.findByEmailIgnoreCase("bank-owner@example.com").orElseThrow().getId();

        MvcResult linkResult = mockMvc.perform(post("/api/bank-connections/link")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mobile\":\"+61412345678\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.provider").value("basiq"))
                .andExpect(jsonPath("$.url").value("https://connect.basiq.io/test-consent"))
                .andReturn();
        UUID connectionId = UUID.fromString(
                objectMapper.readTree(linkResult.getResponse().getContentAsString()).path("connectionId").asText()
        );

        assertThat(PROVIDER_REQUESTS).anyMatch(request ->
                request.path().endsWith("/auth_link") && request.body().contains("+61412345678")
        );

        mockMvc.perform(get("/api/bank-connections").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(connectionId.toString()))
                .andExpect(jsonPath("$[0].status").value("awaiting-consent"))
                .andExpect(jsonPath("$[0].accountCount").value(0));

        mockMvc.perform(post("/api/bank-connections/{connectionId}/sync", connectionId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("connected"))
                .andExpect(jsonPath("$.accountCount").value(1))
                .andExpect(jsonPath("$.createdAccounts").value(1))
                .andExpect(jsonPath("$.createdTransactions").value(3))
                .andExpect(jsonPath("$.updatedTransactions").value(0))
                .andExpect(jsonPath("$.ignoredRecords").value(0));

        mockMvc.perform(get("/api/bank-connections").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(connectionId.toString()))
                .andExpect(jsonPath("$[0].status").value("connected"))
                .andExpect(jsonPath("$[0].accountCount").value(1));

        Account account = accountRepository.findAll().get(0);
        assertThat(account.getType()).isEqualTo(AccountType.BANK);
        assertThat(account.getName()).isEqualTo("Everyday Account");
        assertThat(account.getInstitutionName()).isEqualTo("AU00000");
        assertThat(account.getExternalProvider()).isEqualTo("basiq");
        assertThat(account.getExternalAccountId()).isEqualTo("account-1");
        assertThat(account.getBalance()).isEqualByComparingTo("425.50");

        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": -5,
                                  "description": "Manual adjustment",
                                  "transactionDate": "2026-10-11",
                                  "accountName": "Everyday Account"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Bank account balances are controlled by bank sync. Use a different account name."
                ));
        mockMvc.perform(patch("/api/accounts/{accountId}", account.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currency\":\"USD\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/accounts/{accountId}", account.getId()).session(session))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Disconnect the bank connection to remove imported bank accounts."
                ));

        List<FinancialTransaction> transactions = transactionRepository
                .findAllByAccountUserIdAndExternalProvider(userId, "basiq");
        assertThat(transactions).hasSize(3)
                .allSatisfy(transaction -> {
                    assertThat(transaction.getSource()).isEqualTo(TransactionSource.API);
                    assertThat(transaction.getExternalProvider()).isEqualTo("basiq");
                });

        FinancialTransaction salary = transaction(transactions, "transaction-1");
        FinancialTransaction cafe = transaction(transactions, "transaction-2");
        FinancialTransaction interest = transaction(transactions, "transaction-3");
        assertThat(salary.getCategory().getName()).isEqualTo("Income");
        assertThat(salary.getCategory().isDefaultCategory()).isTrue();
        assertThat(cafe.getCategory().getName()).isEqualTo("Food");
        assertThat(cafe.getCategory().isDefaultCategory()).isTrue();
        assertThat(interest.getCategory()).isNull();
        assertThat(categoryRepository.findByDefaultCategoryFalse()).isEmpty();

        mockMvc.perform(patch("/api/transactions/{transactionId}", salary.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("api"));
        Category transfersIn = categoryRepository
                .findByDefaultCategoryTrueAndNameAndParentCategoryIsNull("Transfers In")
                .orElseThrow();
        mockMvc.perform(patch("/api/transactions/{transactionId}", interest.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":\"%s\"}".formatted(transfersIn.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryName").value("Transfers In"));
        mockMvc.perform(patch("/api/transactions/{transactionId}", interest.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":-1}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/bank-connections/{connectionId}/sync", connectionId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdAccounts").value(0))
                .andExpect(jsonPath("$.createdTransactions").value(0))
                .andExpect(jsonPath("$.updatedTransactions").value(3));
        assertThat(accountRepository.count()).isEqualTo(1);
        assertThat(transactionRepository.count()).isEqualTo(3);
        assertThat(transactionRepository.findByIdAndAccountUserId(salary.getId(), userId).orElseThrow()
                .getCategory().getName()).isEqualTo("Income");
        assertThat(transactionRepository.findByIdAndAccountUserId(interest.getId(), userId).orElseThrow()
                .getCategory().getName()).isEqualTo("Transfers In");
        assertThat(categoryRepository.findByDefaultCategoryFalse()).isEmpty();

        includePendingTransaction = false;
        mockMvc.perform(post("/api/bank-connections/{connectionId}/sync", connectionId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdTransactions").value(0))
                .andExpect(jsonPath("$.updatedTransactions").value(2))
                .andExpect(jsonPath("$.removedPendingTransactions").value(1));
        assertThat(transactionRepository.count()).isEqualTo(2);

        mockMvc.perform(delete("/api/bank-connections/{connectionId}", connectionId).session(session))
                .andExpect(status().isNoContent());

        assertThat(connectionRepository.count()).isZero();
        assertThat(accountRepository.count()).isZero();
        assertThat(transactionRepository.count()).isZero();
        assertThat(PROVIDER_REQUESTS).anyMatch(request ->
                request.method().equals("DELETE") && request.path().equals("/users/basiq-user-1")
        );
    }

    @Test
    void preventsAnotherUserFromSyncingOrDeletingConnection() throws Exception {
        MockHttpSession owner = register("owner@example.com");
        MvcResult result = mockMvc.perform(post("/api/bank-connections/link")
                        .session(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mobile\":\"+61412345678\"}"))
                .andExpect(status().isOk())
                .andReturn();
        UUID connectionId = UUID.fromString(
                objectMapper.readTree(result.getResponse().getContentAsString()).path("connectionId").asText()
        );
        MockHttpSession other = register("other@example.com");

        mockMvc.perform(post("/api/bank-connections/{connectionId}/sync", connectionId).session(other))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/bank-connections/{connectionId}", connectionId).session(other))
                .andExpect(status().isNotFound());

        assertThat(connectionRepository.findById(connectionId)).isPresent();
    }

    @Test
    void deletingApplicationUserAlsoDeletesProviderUser() throws Exception {
        MockHttpSession session = register("delete-connected-user@example.com");
        mockMvc.perform(post("/api/bank-connections/link")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mobile\":\"+61412345678\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/auth/me")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Test pass 123!\"}"))
                .andExpect(status().isNoContent());

        assertThat(connectionRepository.count()).isZero();
        assertThat(userRepository.count()).isZero();
        assertThat(PROVIDER_REQUESTS).anyMatch(request ->
                request.method().equals("DELETE") && request.path().equals("/users/basiq-user-1")
        );
    }

    @Test
    void disabledClientReturnsServiceUnavailableWithoutNetworkCall() {
        BasiqClient disabled = new BasiqClient(
                new ObjectMapper().findAndRegisterModules(),
                "",
                "https://au-api.basiq.io",
                "3.0"
        );

        assertThatThrownBy(disabled::requireConfigured)
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    private MockHttpSession register(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Bank Test User","email":"%s","password":"Test pass 123!"}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private static HttpServer startProviderServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", BankConnectionControllerTests::handleProviderRequest);
            server.start();
            return server;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static void handleProviderRequest(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String path = exchange.getRequestURI().getPath();
        String query = exchange.getRequestURI().getRawQuery();
        PROVIDER_REQUESTS.add(new CapturedRequest(exchange.getRequestMethod(), path, query, body));

        if (path.equals("/token") && exchange.getRequestMethod().equals("POST")) {
            sendJson(exchange, 200, "{\"access_token\":\"" + UUID.randomUUID() + "\",\"token_type\":\"Bearer\",\"expires_in\":3600}");
            return;
        }
        if (path.equals("/users") && exchange.getRequestMethod().equals("POST")) {
            sendJson(exchange, 201, "{\"type\":\"user\",\"id\":\"basiq-user-1\"}");
            return;
        }
        if (path.equals("/users/basiq-user-1/auth_link") && exchange.getRequestMethod().equals("POST")) {
            sendJson(exchange, 201, """
                    {
                      "type":"auth_link",
                      "expiresAt":"2026-12-01T00:00:00Z",
                      "links":{"public":"https://connect.basiq.io/test-consent"}
                    }
                    """);
            return;
        }
        if (path.equals("/users/basiq-user-1/connections") && exchange.getRequestMethod().equals("GET")) {
            sendJson(exchange, 200, "{\"type\":\"list\",\"data\":[{\"id\":\"connection-1\",\"status\":\"active\"}]}");
            return;
        }
        if (path.equals("/users/basiq-user-1/accounts") && exchange.getRequestMethod().equals("GET")) {
            sendJson(exchange, 200, """
                    {
                      "type":"list",
                      "data":[{
                        "id":"account-1",
                        "name":"Everyday Account",
                        "displayName":"Everyday",
                        "institution":"AU00000",
                        "balance":"425.50",
                        "currency":"AUD"
                      }],
                      "links":{"self":"/users/basiq-user-1/accounts"}
                    }
                    """);
            return;
        }
        if (path.equals("/users/basiq-user-1/transactions") && exchange.getRequestMethod().equals("GET")) {
            if (query != null && query.contains("next=page-2")) {
                if (includePendingTransaction) {
                    sendJson(exchange, 200, pendingTransactionPage());
                } else {
                    sendJson(exchange, 200, """
                            {"type":"list","count":0,"size":0,"data":[],"links":{"self":"/users/basiq-user-1/transactions"}}
                            """);
                }
            } else {
                String next = PROVIDER_BASE_URL + "/users/basiq-user-1/transactions?next=page-2";
                sendJson(exchange, 200, firstTransactionPage(next));
            }
            return;
        }
        if (path.equals("/users/basiq-user-1") && exchange.getRequestMethod().equals("DELETE")) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return;
        }
        sendJson(exchange, 404, "{\"type\":\"list\",\"correlationId\":\"test-missing\",\"data\":[]}");
    }

    private static String firstTransactionPage(String next) {
        return """
                {
                  "type":"list",
                  "count":2,
                  "size":2,
                  "data":[
                    {
                      "id":"transaction-1",
                      "status":"posted",
                      "description":"Salary",
                      "account":"account-1",
                      "amount":"100.00",
                      "postDate":"2026-10-09T00:00:00Z",
                      "transactionDate":"2026-10-09T00:00:00Z",
                      "class":"direct-credit"
                    },
                    {
                      "id":"transaction-3",
                      "status":"posted",
                      "description":"Savings interest",
                      "account":"account-1",
                      "amount":"5.00",
                      "postDate":"2026-10-08T00:00:00Z",
                      "transactionDate":"2026-10-08T00:00:00Z",
                      "class":"interest"
                    }
                  ],
                  "links":{
                    "self":"/users/basiq-user-1/transactions",
                    "next":"%s"
                  }
                }
                """.formatted(next);
    }

    private static String pendingTransactionPage() {
        return """
                {
                  "type":"list",
                  "count":1,
                  "size":1,
                  "data":[{
                    "id":"transaction-2",
                    "status":"pending",
                    "description":"Pending cafe",
                    "account":"account-1",
                    "amount":"-20.00",
                    "postDate":null,
                    "transactionDate":"2026-10-10T12:00:00Z",
                    "class":"payment",
                    "subClass":{
                      "code":"4511",
                      "title":"Cafes and Restaurants"
                    },
                    "enrich":{
                      "category":{
                        "anzsic":{
                          "division":{"code":"H","title":"Accommodation and Food Services"},
                          "class":{"code":"4511","title":"Cafes and Restaurants"}
                        }
                      }
                    }
                  }],
                  "links":{"self":"/users/basiq-user-1/transactions"}
                }
                """;
    }

    private static FinancialTransaction transaction(
            List<FinancialTransaction> transactions,
            String externalTransactionId
    ) {
        return transactions.stream()
                .filter(transaction -> externalTransactionId.equals(transaction.getExternalTransactionId()))
                .findFirst()
                .orElseThrow();
    }

    private static void sendJson(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private record CapturedRequest(String method, String path, String query, String body) {
    }
}

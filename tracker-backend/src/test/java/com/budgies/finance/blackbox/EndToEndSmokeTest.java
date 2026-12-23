package com.budgies.finance.blackbox;

import io.restassured.RestAssured;
import io.restassured.filter.cookie.CookieFilter;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

/**
 * Black-box regression test for the manual "End-to-End Smoke Test" documented in
 * README.md. Every call here goes over real HTTP through RestAssured against a fully
 * started app (random port, H2 database) - no MockMvc, no access to Spring beans or
 * repositories. Session state is carried the same way a browser would carry it: via the
 * JSESSIONID cookie, captured per user with a RestAssured CookieFilter.
 * <p>
 * Steps 19-20 of the README script (linking and syncing a real Basiq sandbox
 * connection) are intentionally not automated here: they need a live BASIQ_API_KEY and
 * an external hosted-consent flow, so they stay a manual step.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class EndToEndSmokeTest {

    @LocalServerPort
    private int port;

    private final CookieFilter userASession = new CookieFilter();
    private final CookieFilter userBSession = new CookieFilter();

    private String userAEmail;
    private String defaultExpenseCategoryId;
    private String csvImportAccountId;
    private int csvImportedCount;
    private String overlimitCategoryId;

    @BeforeAll
    void configureRestAssured() {
        RestAssured.baseURI = "http://localhost";
        RestAssured.port = port;
    }

    @Test
    @Order(1)
    void statusEndpointReportsRunning() {
        given()
                .when().get("/api/status")
                .then()
                .statusCode(200)
                .body("status", equalTo("running"));
    }

    @Test
    @Order(2)
    void registeringLowercasesTheEmailAndStartsASession() {
        Response response = given()
                .filter(userASession)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "name", "Ada Lovelace",
                        "email", "Ada.LOVELACE+SmokeTest@Example.COM",
                        "password", "Valid pass 123!"
                ))
                .when().post("/api/auth/register")
                .then()
                .statusCode(201)
                .extract().response();

        userAEmail = response.jsonPath().getString("email");
        assertThat(userAEmail).isEqualTo("ada.lovelace+smoketest@example.com");
    }

    @Test
    @Order(3)
    void sessionSurvivesAFollowUpRequestToMe() {
        given()
                .filter(userASession)
                .when().get("/api/auth/me")
                .then()
                .statusCode(200)
                .body("email", equalTo(userAEmail));
    }

    @Test
    @Order(4)
    void transactionOptionsExposeADefaultExpenseCategory() {
        Response response = given()
                .filter(userASession)
                .when().get("/api/transactions/options")
                .then()
                .statusCode(200)
                .extract().response();

        List<Map<String, Object>> categories = response.jsonPath().getList("categories");
        defaultExpenseCategoryId = categories.stream()
                .filter(category -> "expense".equals(category.get("type")))
                .filter(category -> Boolean.TRUE.equals(category.get("isDefault")))
                .map(category -> (String) category.get("id"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Expected at least one default expense category."));

        overlimitCategoryId = defaultExpenseCategoryId;
    }

    @Test
    @Order(5)
    void createsANegativeManualTransactionWithADefaultCategory() {
        Response response = given()
                .filter(userASession)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "amount", new BigDecimal("-150.00"),
                        "description", "Groceries",
                        "transactionDate", LocalDate.now().toString(),
                        "categoryId", defaultExpenseCategoryId,
                        "accountName", "Everyday"
                ))
                .when().post("/api/transactions")
                .then()
                .statusCode(201)
                .body("accountName", equalTo("Everyday"))
                .extract().response();

        assertThat(new BigDecimal(response.jsonPath().getString("amount")))
                .isEqualByComparingTo("-150.00");
    }

    @Test
    @Order(6)
    void createsAPositiveManualTransactionWithoutACategory() {
        given()
                .filter(userASession)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "amount", new BigDecimal("500.00"),
                        "description", "Gift",
                        "transactionDate", LocalDate.now().minusDays(1).toString(),
                        "accountName", "Everyday"
                ))
                .when().post("/api/transactions")
                .then()
                .statusCode(201)
                .body("categoryId", nullValue());
    }

    @Test
    @Order(7)
    void listsTransactionsNewestDateFirst() {
        Response response = given()
                .filter(userASession)
                .when().get("/api/transactions")
                .then()
                .statusCode(200)
                .extract().response();

        List<String> dates = response.jsonPath().getList("transactionDate", String.class);
        assertThat(dates).hasSize(2);
        List<String> sortedDescending = dates.stream().sorted(Comparator.reverseOrder()).toList();
        assertThat(dates).isEqualTo(sortedDescending);
    }

    @Test
    @Order(8)
    void importsACsvStatementIntoANamedAccount() {
        String csv = """
                21/08/2026,"-7.63","City bus fare","+2540.00"
                20/08/2026,"-22.16","Dinner delivery","+2547.63"
                19/08/2026,"+850.00","Payroll deposit","+2569.79"
                """;

        Response response = given()
                .filter(userASession)
                .multiPart("file", "statement.csv", csv.getBytes(), "text/csv")
                .queryParam("accountName", "CommBank Everyday")
                .queryParam("currency", "AUD")
                .when().post("/api/transactions/import")
                .then()
                .statusCode(201)
                .body("accountName", equalTo("CommBank Everyday"))
                .extract().response();

        csvImportedCount = response.jsonPath().getInt("importedCount");
        csvImportAccountId = response.jsonPath().getString("accountId");
        assertThat(csvImportedCount).isEqualTo(3);
    }

    @Test
    @Order(9)
    void importedTransactionsAreListedAgainstTheImportedAccount() {
        Response response = given()
                .filter(userASession)
                .when().get("/api/transactions")
                .then()
                .statusCode(200)
                .extract().response();

        List<Map<String, Object>> transactions = response.jsonPath().getList("");
        long importedForAccount = transactions.stream()
                .filter(transaction -> csvImportAccountId.equals(transaction.get("accountId")))
                .filter(transaction -> "import".equals(transaction.get("source")))
                .count();
        assertThat(importedForAccount).isEqualTo(csvImportedCount);
    }

    @Test
    @Order(10)
    void exportReturnsACsvBlobNotJson() {
        given()
                .filter(userASession)
                .when().get("/api/transactions/export")
                .then()
                .statusCode(200)
                .contentType(equalTo("text/csv;charset=UTF-8"));
    }

    @Test
    @Order(11)
    void logoutEndsTheSessionSoTransactionsBecomeUnauthorized() {
        given()
                .filter(userASession)
                .when().post("/api/auth/logout")
                .then()
                .statusCode(204);

        given()
                .filter(userASession)
                .when().get("/api/transactions")
                .then()
                .statusCode(401);
    }

    @Test
    @Order(12)
    void aSecondUserNeverSeesTheFirstUsersData() {
        given()
                .filter(userBSession)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "name", "Second User",
                        "email", "second.user+smoketest@example.com",
                        "password", "Different pass 456!"
                ))
                .when().post("/api/auth/register")
                .then()
                .statusCode(201);

        given()
                .filter(userBSession)
                .when().get("/api/accounts")
                .then()
                .statusCode(200)
                .body("size()", equalTo(0));

        given()
                .filter(userBSession)
                .when().get("/api/transactions")
                .then()
                .statusCode(200)
                .body("size()", equalTo(0));
    }

    @Test
    @Order(13)
    void loggingBackInAsTheFirstUserRestoresTheirSession() {
        given()
                .filter(userASession)
                .contentType(ContentType.JSON)
                .body(Map.of("email", userAEmail, "password", "Valid pass 123!"))
                .when().post("/api/auth/login")
                .then()
                .statusCode(200)
                .body("email", equalTo(userAEmail));

        given()
                .filter(userASession)
                .when().get("/api/transactions")
                .then()
                .statusCode(200)
                .body("size()", equalTo(5));
    }

    @Test
    @Order(14)
    void aBudgetLimitBelowExistingSpendTriggersAnOverlimitAlert() {
        String budgetId = given()
                .filter(userASession)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "name", "Smoke Test Budget",
                        "totalAmount", new BigDecimal("1000.00"),
                        "period", "monthly",
                        "startDate", LocalDate.now().withDayOfMonth(1).toString()
                ))
                .when().post("/api/budgets")
                .then()
                .statusCode(201)
                .extract().response().jsonPath().getString("id");

        // The expense transaction from Order(5) already spent 150.00 in this category
        // this month, so setting a 50.00 limit must trip the alert immediately.
        given()
                .filter(userASession)
                .contentType(ContentType.JSON)
                .body(Map.of("limitAmount", new BigDecimal("50.00"), "ruleType", "hard_limit"))
                .when().put("/api/budgets/{budgetId}/categories/{categoryId}", budgetId, overlimitCategoryId)
                .then()
                .statusCode(200);

        Response alerts = given()
                .filter(userASession)
                .queryParam("unreadOnly", true)
                .when().get("/api/alerts")
                .then()
                .statusCode(200)
                .extract().response();

        List<Map> overlimitAlerts = alerts.jsonPath().getList("", Map.class).stream()
                .filter(alert -> "overlimit".equals(alert.get("type")))
                .toList();
        assertThat(overlimitAlerts).hasSize(1);
    }

    @Test
    @Order(15)
    void theOverlimitAlertCanBeMarkedRead() {
        Response unread = given()
                .filter(userASession)
                .queryParam("unreadOnly", true)
                .when().get("/api/alerts")
                .then()
                .statusCode(200)
                .extract().response();

        String alertId = unread.jsonPath().getList("", Map.class).stream()
                .filter(alert -> "overlimit".equals(alert.get("type")))
                .map(alert -> (String) alert.get("id"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Expected an unread overlimit alert."));

        given()
                .filter(userASession)
                .when().patch("/api/alerts/{alertId}/read", alertId)
                .then()
                .statusCode(200)
                .body("read", equalTo(true));
    }

    @Test
    @Order(16)
    void aSavingsGoalCompletesAfterASufficientContributionAndRaisesAnAlert() {
        String goalId = given()
                .filter(userASession)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "name", "Smoke Test Goal",
                        "targetAmount", new BigDecimal("100.00"),
                        "targetDate", LocalDate.now().plusMonths(6).toString()
                ))
                .when().post("/api/goals")
                .then()
                .statusCode(201)
                .extract().response().jsonPath().getString("id");

        given()
                .filter(userASession)
                .contentType(ContentType.JSON)
                .body(Map.of("amount", new BigDecimal("100.00")))
                .when().post("/api/goals/{goalId}/contributions", goalId)
                .then()
                .statusCode(200)
                .body("status", equalTo("completed"));

        Response alerts = given()
                .filter(userASession)
                .when().get("/api/alerts")
                .then()
                .statusCode(200)
                .extract().response();

        long goalCompletedAlerts = alerts.jsonPath().getList("", Map.class).stream()
                .filter(alert -> "goal_completed".equals(alert.get("type")))
                .count();
        assertThat(goalCompletedAlerts).isEqualTo(1);
    }
}

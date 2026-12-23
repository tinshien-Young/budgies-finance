package com.budgies.finance;

import com.budgies.finance.account.repository.AccountRepository;
import com.budgies.finance.alert.repository.AlertRepository;
import com.budgies.finance.auth.repository.UserRepository;
import com.budgies.finance.budget.repository.BudgetCategoryRepository;
import com.budgies.finance.budget.repository.BudgetRepository;
import com.budgies.finance.category.model.Category;
import com.budgies.finance.category.repository.CategoryRepository;
import com.budgies.finance.goal.repository.GoalRepository;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PlanningControllerTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AlertRepository alertRepository;
    @Autowired private BudgetCategoryRepository budgetCategoryRepository;
    @Autowired private BudgetRepository budgetRepository;
    @Autowired private GoalRepository goalRepository;
    @Autowired private FinancialTransactionRepository transactionRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private UserRepository userRepository;

    @BeforeEach
    void clearData() {
        alertRepository.deleteAll();
        budgetCategoryRepository.deleteAll();
        budgetRepository.deleteAll();
        goalRepository.deleteAll();
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
        var customCategories = categoryRepository.findByDefaultCategoryFalse();
        customCategories.forEach(Category::clearParentCategory);
        categoryRepository.saveAllAndFlush(customCategories);
        categoryRepository.deleteAll(customCategories);
        userRepository.deleteAll();
    }

    @Test
    void createsBudgetLimitAndOverlimitAlertThenMarksItRead() throws Exception {
        MockHttpSession session = register("planner@example.com");
        UUID foodId = categoryRepository.findByDefaultCategoryTrueAndNameAndParentCategoryIsNull("Food")
                .orElseThrow().getId();

        MvcResult budgetResult = mockMvc.perform(post("/api/budgets")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Weekly food","totalAmount":100,"period":"weekly","startDate":"2026-09-01"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(100))
                .andExpect(jsonPath("$.endDate").value("2026-09-07"))
                .andReturn();
        UUID budgetId = responseId(budgetResult);

        mockMvc.perform(put("/api/budgets/{budgetId}/categories/{categoryId}", budgetId, foodId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"limitAmount\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.limitAmount").value(10))
                .andExpect(jsonPath("$.ruleType").value("hard_limit"));

        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount":-12,
                                  "description":"Groceries",
                                  "transactionDate":"2026-09-03",
                                  "categoryId":"%s",
                                  "accountName":"Everyday"
                                }
                                """.formatted(foodId)))
                .andExpect(status().isCreated());

        MvcResult alertsResult = mockMvc.perform(get("/api/alerts").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("overlimit"))
                .andExpect(jsonPath("$[0].read").value(false))
                .andReturn();
        UUID alertId = UUID.fromString(
                objectMapper.readTree(alertsResult.getResponse().getContentAsString()).get(0).path("id").asText()
        );

        mockMvc.perform(patch("/api/alerts/{alertId}/read", alertId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        mockMvc.perform(get("/api/budgets/{budgetId}", budgetId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryLimits.length()").value(1));
    }

    @Test
    void updatesBudgetTotalAmountAndRejectsOtherUsersAndInvalidAmounts() throws Exception {
        MockHttpSession session = register("owner@example.com");

        MvcResult budgetResult = mockMvc.perform(post("/api/budgets")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Monthly essentials","totalAmount":500,"period":"monthly","startDate":"2026-09-01"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        UUID budgetId = responseId(budgetResult);

        mockMvc.perform(patch("/api/budgets/{budgetId}", budgetId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"totalAmount\":750}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(750));

        mockMvc.perform(get("/api/budgets/{budgetId}", budgetId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(750));

        mockMvc.perform(patch("/api/budgets/{budgetId}", budgetId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"totalAmount\":0}"))
                .andExpect(status().isBadRequest());

        MockHttpSession otherSession = register("intruder@example.com");
        mockMvc.perform(patch("/api/budgets/{budgetId}", budgetId)
                        .session(otherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"totalAmount\":1}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/budgets/{budgetId}", budgetId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(750));
    }

    @Test
    void tracksGoalContributionsAndCreatesCompletionAlert() throws Exception {
        MockHttpSession session = register("saver@example.com");

        MvcResult goalResult = mockMvc.perform(post("/api/goals")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Holiday","targetAmount":100,"targetDate":"2099-12-31"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("in_progress"))
                .andReturn();
        UUID goalId = responseId(goalResult);

        mockMvc.perform(post("/api/goals/{goalId}/contributions", goalId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":40}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentAmount").value(40))
                .andExpect(jsonPath("$.progressPercent").value(40));

        mockMvc.perform(post("/api/goals/{goalId}/contributions", goalId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":60}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentAmount").value(100))
                .andExpect(jsonPath("$.status").value("completed"));

        mockMvc.perform(get("/api/alerts?unreadOnly=true").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("goal_completed"));
    }

    @Test
    void requiresAuthenticationForPlanningEndpoints() throws Exception {
        UUID id = UUID.randomUUID();
        mockMvc.perform(get("/api/budgets")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/budgets").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/budgets/{id}", id).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/goals")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/alerts")).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/alerts/{id}/read", id)).andExpect(status().isUnauthorized());
    }

    @Test
    void listsAndFetchesTheAuthenticatedUsersGoals() throws Exception {
        MockHttpSession session = register("goallist@example.com");

        MvcResult createResult = mockMvc.perform(post("/api/goals")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Emergency fund","targetAmount":500,"targetDate":"2099-12-31"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        UUID goalId = responseId(createResult);

        mockMvc.perform(get("/api/goals").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Emergency fund"));

        mockMvc.perform(get("/api/goals/{goalId}", goalId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Emergency fund"))
                .andExpect(jsonPath("$.targetAmount").value(500));
    }

    @Test
    void rejectsOperationsOnAGoalThatDoesNotExist() throws Exception {
        MockHttpSession session = register("missinggoal@example.com");
        UUID randomId = UUID.randomUUID();

        mockMvc.perform(get("/api/goals/{goalId}", randomId).session(session))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Goal was not found."));

        mockMvc.perform(post("/api/goals/{goalId}/contributions", randomId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":10}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsContributionsThatWouldMakeTheGoalAmountTooLarge() throws Exception {
        MockHttpSession session = register("hugecontribution@example.com");

        MvcResult goalResult = mockMvc.perform(post("/api/goals")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Big goal","targetAmount":100,"targetDate":"2099-12-31"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        UUID goalId = responseId(goalResult);

        mockMvc.perform(post("/api/goals/{goalId}/contributions", goalId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":999999999999.99}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("completed"));

        mockMvc.perform(post("/api/goals/{goalId}/contributions", goalId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":0.01}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Contribution would make the goal amount too large."));
    }

    @Test
    void rejectsGoalCreationWhenTheAuthenticatedUserNoLongerExists() throws Exception {
        MockHttpSession session = register("ghostgoal@example.com");
        userRepository.deleteAll();

        mockMvc.perform(post("/api/goals")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ghost","targetAmount":10,"targetDate":"2099-12-31"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication is required."));
    }

    private MockHttpSession register(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Planner","email":"%s","password":"Valid pass 123!"}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private UUID responseId(MvcResult result) throws Exception {
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return UUID.fromString(response.path("id").asText());
    }
}

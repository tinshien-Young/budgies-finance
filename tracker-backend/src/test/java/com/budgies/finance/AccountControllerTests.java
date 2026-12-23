package com.budgies.finance;

import com.budgies.finance.account.model.Account;
import com.budgies.finance.account.model.AccountType;
import com.budgies.finance.account.repository.AccountRepository;
import com.budgies.finance.alert.repository.AlertRepository;
import com.budgies.finance.auth.model.User;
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
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AccountControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private FinancialTransactionRepository transactionRepository;

    @Autowired
    private AlertRepository alertRepository;

    @Autowired
    private BudgetCategoryRepository budgetCategoryRepository;

    @Autowired
    private BudgetRepository budgetRepository;

    @Autowired
    private GoalRepository goalRepository;

    @BeforeEach
    void clearData() {
        alertRepository.deleteAll();
        budgetCategoryRepository.deleteAll();
        budgetRepository.deleteAll();
        goalRepository.deleteAll();
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
        List<Category> customCategories = categoryRepository.findByDefaultCategoryFalse();
        customCategories.forEach(Category::clearParentCategory);
        categoryRepository.saveAllAndFlush(customCategories);
        categoryRepository.deleteAll(customCategories);
        categoryRepository.flush();
        userRepository.deleteAll();
    }

    @Test
    void requiresAuthenticationForEveryAccountMethod() throws Exception {
        UUID accountId = UUID.randomUUID();

        mockMvc.perform(get("/api/accounts"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/accounts/{accountId}", accountId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Wallet\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/accounts/{accountId}", accountId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Renamed\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/accounts/{accountId}", accountId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createsManualAccountsAndNormalizesCurrency() throws Exception {
        MockHttpSession session = register("ada@example.com");

        MvcResult result = mockMvc.perform(post("/api/accounts")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  Everyday  \",\"currency\":\"nzd\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Everyday"))
                .andExpect(jsonPath("$.type").value("manual"))
                .andExpect(jsonPath("$.balance").value(0))
                .andExpect(jsonPath("$.currency").value("NZD"))
                .andReturn();

        UUID accountId = responseId(result);
        Account account = accountRepository.findById(accountId).orElseThrow();
        assertThat(account.getType()).isEqualTo(AccountType.MANUAL);
        assertThat(account.getCurrency()).isEqualTo("NZD");

        mockMvc.perform(post("/api/accounts")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Wallet\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.currency").value("AUD"));
    }

    @Test
    void listsAndGetsOnlyTheAuthenticatedUsersAccounts() throws Exception {
        MockHttpSession ownerSession = register("owner@example.com");
        User owner = userRepository.findByEmailIgnoreCase("owner@example.com").orElseThrow();
        Account everyday = accountRepository.saveAndFlush(new Account(owner, "Everyday", AccountType.MANUAL, "AUD"));
        accountRepository.saveAndFlush(new Account(owner, "Savings", AccountType.MANUAL, "AUD"));

        MockHttpSession otherSession = register("other@example.com");
        User otherUser = userRepository.findByEmailIgnoreCase("other@example.com").orElseThrow();
        Account hiddenAccount = accountRepository.saveAndFlush(
                new Account(otherUser, "Hidden", AccountType.MANUAL, "AUD")
        );

        mockMvc.perform(get("/api/accounts").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Everyday"))
                .andExpect(jsonPath("$[1].name").value("Savings"));

        mockMvc.perform(get("/api/accounts/{accountId}", everyday.getId()).session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Everyday"));

        mockMvc.perform(get("/api/accounts/{accountId}", hiddenAccount.getId()).session(ownerSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/accounts/{accountId}", hiddenAccount.getId())
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Changed\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/accounts/{accountId}", hiddenAccount.getId()).session(ownerSession))
                .andExpect(status().isNotFound());

        assertThat(otherSession).isNotNull();
    }

    @Test
    void updatesAnOwnedAccountsNameAndCurrency() throws Exception {
        MockHttpSession session = register("update@example.com");
        UUID accountId = createAccount(session, "Wallet", "AUD");

        mockMvc.perform(patch("/api/accounts/{accountId}", accountId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  Travel Wallet  \",\"currency\":\"usd\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Travel Wallet"))
                .andExpect(jsonPath("$.currency").value("USD"));

        Account account = accountRepository.findById(accountId).orElseThrow();
        assertThat(account.getName()).isEqualTo("Travel Wallet");
        assertThat(account.getCurrency()).isEqualTo("USD");
    }

    @Test
    void rejectsDuplicateAccountNamesForTheSameUserIgnoringCase() throws Exception {
        MockHttpSession session = register("duplicates@example.com");
        createAccount(session, "Wallet", "AUD");
        UUID savingsId = createAccount(session, "Savings", "AUD");

        mockMvc.perform(post("/api/accounts")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  wallet  \"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An account with this name already exists."));

        mockMvc.perform(patch("/api/accounts/{accountId}", savingsId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"WALLET\"}"))
                .andExpect(status().isConflict());

        assertThat(accountRepository.findById(savingsId).orElseThrow().getName()).isEqualTo("Savings");
    }

    @Test
    void deletesAnAccountAndItsTransactions() throws Exception {
        MockHttpSession session = register("delete@example.com");

        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": -12.50,
                                  "description": "Lunch",
                                  "transactionDate": "2026-09-02",
                                  "accountName": "Wallet"
                                }
                                """))
                .andExpect(status().isCreated());

        Account account = accountRepository.findAll().get(0);
        mockMvc.perform(get("/api/accounts/{accountId}", account.getId()).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(-12.50));

        mockMvc.perform(delete("/api/accounts/{accountId}", account.getId()).session(session))
                .andExpect(status().isNoContent());

        assertThat(accountRepository.findById(account.getId())).isEmpty();
        assertThat(transactionRepository.count()).isZero();
    }

    @Test
    void validatesAccountNameAndCurrencyBoundaries() throws Exception {
        MockHttpSession session = register("validation@example.com");
        String maximumName = "a".repeat(100);

        mockMvc.perform(post("/api/accounts")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\"}".formatted(maximumName)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/accounts")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\"}".formatted("b".repeat(101))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Account name must be at most 100 characters."));

        mockMvc.perform(post("/api/accounts")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Invalid currency\",\"currency\":\"AU\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Currency must be a three-letter code."));

        UUID accountId = accountRepository.findFirstByUser_IdAndNameIgnoreCaseOrderById(
                userRepository.findByEmailIgnoreCase("validation@example.com").orElseThrow().getId(),
                maximumName
        ).orElseThrow().getId();
        mockMvc.perform(patch("/api/accounts/{accountId}", accountId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Provide a name or currency to update."));
    }
    // test for optimistic locking to ensure that concurrent updates to the same account do not overwrite each other
    @Test
    void savingAStaleAccountThrowsAnOptimisticLockingException() {
        User user = userRepository.saveAndFlush(new User("optimisticlock@example.com", "hash", "Test User"));
        Account account = accountRepository.saveAndFlush(new Account(user, "Wallet", AccountType.MANUAL, "AUD"));
        Account staleCopy = accountRepository.findById(account.getId()).orElseThrow();

        account.adjustBalance(new BigDecimal("10.00"));
        accountRepository.saveAndFlush(account);

        staleCopy.adjustBalance(new BigDecimal("-5.00"));
        assertThatThrownBy(() -> accountRepository.saveAndFlush(staleCopy))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    private UUID createAccount(MockHttpSession session, String name, String currency) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/accounts")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"currency\":\"%s\"}".formatted(name, currency)))
                .andExpect(status().isCreated())
                .andReturn();
        return responseId(result);
    }

    private UUID responseId(MvcResult result) throws Exception {
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return UUID.fromString(response.path("id").asText());
    }

    private MockHttpSession register(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Test User","email":"%s","password":"Test pass 123!"}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}

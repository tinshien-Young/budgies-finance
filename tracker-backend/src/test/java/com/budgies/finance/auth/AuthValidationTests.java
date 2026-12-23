package com.budgies.finance.auth;

import com.budgies.finance.account.repository.AccountRepository;
import com.budgies.finance.alert.repository.AlertRepository;
import com.budgies.finance.auth.repository.UserRepository;
import com.budgies.finance.budget.repository.BudgetCategoryRepository;
import com.budgies.finance.budget.repository.BudgetRepository;
import com.budgies.finance.category.model.Category;
import com.budgies.finance.category.repository.CategoryRepository;
import com.budgies.finance.goal.repository.GoalRepository;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Input validation for /api/auth register, login, password change and profile update.
@SpringBootTest
@AutoConfigureMockMvc
class AuthValidationTests {

    private static final String LENGTH_MESSAGE = "Password must be between 8 and 128 characters.";
    private static final String COMPLEXITY_MESSAGE =
            "Password must contain at least 3 of: uppercase letter, lowercase letter, digit, special character.";
    private static final String VALID_PASSWORD = "Valid pass 123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccountRepository accountRepository;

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
        var customCategories = categoryRepository.findByDefaultCategoryFalse();
        customCategories.forEach(Category::clearParentCategory);
        categoryRepository.saveAllAndFlush(customCategories);
        categoryRepository.deleteAll(customCategories);
        categoryRepository.flush();
        userRepository.deleteAll();
    }

    // ---------- helpers ----------

    // n characters, three classes (upper + lower + digit), no special char.
    private static String passwordOfLength(int n) {
        return "Aa" + "1".repeat(Math.max(0, n - 2));
    }

    private static String registerBody(String email, String password) {
        return "{\"name\":\"Test User\",\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }

    private static String loginBody(String email, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }

    private static String changeBody(String currentPassword, String newPassword) {
        return "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(currentPassword, newPassword);
    }

    private static String profileBody(String name, String email) {
        return "{\"name\":\"%s\",\"email\":\"%s\"}".formatted(name, email);
    }

    private MvcResult register(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email, password)))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private MockHttpSession registerSession(String email, String password) throws Exception {
        return (MockHttpSession) register(email, password).getRequest().getSession(false);
    }

    // ---------- positive ----------

    @Nested
    class Positive {

        @Test
        void registersWhenPasswordMeetsPolicy() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("new.user@example.com", VALID_PASSWORD)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.email").value("new.user@example.com"));
        }

        @Test
        void registersAtMinimumLengthWithThreeCharacterClasses() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("min@example.com", passwordOfLength(8))))
                    .andExpect(status().isCreated());
        }

        @Test
        void logsInWithValidEmailAndPassword() throws Exception {
            register("member@example.com", VALID_PASSWORD);

            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody("member@example.com", VALID_PASSWORD)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("member@example.com"));
        }

        @Test
        void changesPasswordWhenNewPasswordMeetsPolicy() throws Exception {
            MockHttpSession session = (MockHttpSession) register("changer@example.com", VALID_PASSWORD)
                    .getRequest().getSession(false);

            mockMvc.perform(patch("/api/auth/password")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(changeBody(VALID_PASSWORD, "Fresh pass 789!")))
                    .andExpect(status().isNoContent());
        }

        @Test
        void acceptsLongPassphraseBeyondTheOldBcryptByteLimit() throws Exception {
            String passphrase = "Aa1!".repeat(25); // 100 chars, 4 classes

            register("longphrase@example.com", passphrase);

            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody("longphrase@example.com", passphrase)))
                    .andExpect(status().isOk());
        }

        @Test
        void acceptsPassphraseWithSpaces() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("spacey@example.com", "Correct horse 9")))
                    .andExpect(status().isCreated());
        }
    }

    // ---------- negative ----------

    @Nested
    class Negative {

        @Test
        void rejectsRegistrationWhenPasswordTooShort() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("short@example.com", passwordOfLength(7))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(LENGTH_MESSAGE));
        }

        @Test
        void rejectsRegistrationWhenPasswordHasOneCharacterClass() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("weak1@example.com", "lowercaseonly")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(COMPLEXITY_MESSAGE));
        }

        @Test
        void rejectsRegistrationWhenPasswordHasOnlyTwoCharacterClasses() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("weak2@example.com", "lowercase123")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(COMPLEXITY_MESSAGE));
        }

        @Test
        void rejectsRegistrationWhenPasswordBlank() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("blank@example.com", "")))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void rejectsRegistrationWhenEmailMalformed() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("not-an-email", VALID_PASSWORD)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Email must be valid."));
        }

        @Test
        void rejectsLoginWhenPasswordTooShort() throws Exception {
            register("login.short@example.com", VALID_PASSWORD);

            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody("login.short@example.com", passwordOfLength(7))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(LENGTH_MESSAGE));
        }

        @Test
        void rejectsLoginWhenEmailMalformed() throws Exception {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody("bad-email", VALID_PASSWORD)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Email must be valid."));
        }

        @Test
        void rejectsLoginWhenPasswordFieldMissing() throws Exception {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"member@example.com\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Password is required."));
        }

        @Test
        void rejectsPasswordChangeWhenNewPasswordTooShort() throws Exception {
            MockHttpSession session = (MockHttpSession) register("pc.short@example.com", VALID_PASSWORD)
                    .getRequest().getSession(false);

            mockMvc.perform(patch("/api/auth/password")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(changeBody(VALID_PASSWORD, passwordOfLength(7))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(LENGTH_MESSAGE));
        }

        @Test
        void rejectsPasswordChangeWhenNewPasswordLacksComplexity() throws Exception {
            MockHttpSession session = (MockHttpSession) register("pc.weak@example.com", VALID_PASSWORD)
                    .getRequest().getSession(false);

            mockMvc.perform(patch("/api/auth/password")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(changeBody(VALID_PASSWORD, "lowercaseonly")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(COMPLEXITY_MESSAGE));
        }
    }

    // ---------- edge cases ----------

    @Nested
    class EdgeCases {

        @Test
        void acceptsPasswordAtExactMinimumLength() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("exact.min@example.com", passwordOfLength(8))))
                    .andExpect(status().isCreated());
        }

        @Test
        void rejectsPasswordOneCharBelowMinimum() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("below.min@example.com", passwordOfLength(7))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(LENGTH_MESSAGE));
        }

        @Test
        void acceptsPasswordAtExactMaximumLength() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("exact.max@example.com", passwordOfLength(128))))
                    .andExpect(status().isCreated());
        }

        @Test
        void rejectsPasswordOneCharAboveMaximum() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("above.max@example.com", passwordOfLength(129))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(LENGTH_MESSAGE));
        }

        @Test
        void acceptsPasswordWithExactlyThreeCharacterClasses() throws Exception {
            // upper + lower + digit, no special
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("threeclass@example.com", "Password123")))
                    .andExpect(status().isCreated());
        }

        @Test
        void rejectsWhitespaceOnlyPassword() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("spaces@example.com", "          ")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Password is required."));
        }

        @Test
        void loginPolicyRunsBeforeCredentialCheck() throws Exception {
            // No such user, but the short password is rejected as 400, not 401.
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody("ghost@example.com", passwordOfLength(4))))
                    .andExpect(status().isBadRequest());
        }
    }

    // ---------- profile view / update ----------

    @Nested
    class ProfileUpdate {

        @Test
        void returnsCurrentNameAndEmail() throws Exception {
            MockHttpSession session = registerSession("viewer@example.com", VALID_PASSWORD);

            mockMvc.perform(get("/api/auth/me").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Test User"))
                    .andExpect(jsonPath("$.email").value("viewer@example.com"));
        }

        @Test
        void updatesNameAndPersistsIt() throws Exception {
            MockHttpSession session = registerSession("rename@example.com", VALID_PASSWORD);

            mockMvc.perform(patch("/api/auth/me")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(profileBody("Renamed User", "rename@example.com")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Renamed User"));

            mockMvc.perform(get("/api/auth/me").session(session))
                    .andExpect(jsonPath("$.name").value("Renamed User"));
        }

        @Test
        void updatesEmailToAnUnusedAddress() throws Exception {
            MockHttpSession session = registerSession("old.address@example.com", VALID_PASSWORD);

            mockMvc.perform(patch("/api/auth/me")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(profileBody("Test User", "new.address@example.com")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("new.address@example.com"));
        }

        @Test
        void rejectsEmailAlreadyUsedByAnotherAccount() throws Exception {
            register("taken@example.com", VALID_PASSWORD);
            MockHttpSession session = registerSession("mover@example.com", VALID_PASSWORD);

            mockMvc.perform(patch("/api/auth/me")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(profileBody("Test User", "taken@example.com")))
                    .andExpect(status().isConflict());
        }

        @Test
        void keepsTheSameEmailWhenOnlyChangingName() throws Exception {
            MockHttpSession session = registerSession("stable@example.com", VALID_PASSWORD);

            mockMvc.perform(patch("/api/auth/me")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(profileBody("Nickname", "stable@example.com")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("stable@example.com"));
        }

        @Test
        void rejectsMalformedEmail() throws Exception {
            MockHttpSession session = registerSession("valid@example.com", VALID_PASSWORD);

            mockMvc.perform(patch("/api/auth/me")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(profileBody("Test User", "not-an-email")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Email must be valid."));
        }

        @Test
        void rejectsBlankName() throws Exception {
            MockHttpSession session = registerSession("named@example.com", VALID_PASSWORD);

            mockMvc.perform(patch("/api/auth/me")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(profileBody("   ", "named@example.com")))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void rejectsUpdateWithoutAnAuthenticatedSession() throws Exception {
            mockMvc.perform(patch("/api/auth/me")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(profileBody("Test User", "anon@example.com")))
                    .andExpect(status().isUnauthorized());
        }
    }
}

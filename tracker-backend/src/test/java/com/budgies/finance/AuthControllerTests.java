package com.budgies.finance;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTests {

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
    private PasswordEncoder passwordEncoder;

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
    void registersUserWithHashedPasswordAndAuthenticatedSession() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ada Lovelace","email":"ADA@example.com","password":"Correct horse battery 9!"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Ada Lovelace"))
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andReturn();

        User user = userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow();
        assertThat(user.getPasswordHash()).isNotEqualTo("Correct horse battery 9!");
        assertThat(user.getPasswordHash()).startsWith("{pbkdf2}");
        assertThat(passwordEncoder.matches("Correct horse battery 9!", user.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.encode("Correct horse battery 9!"))
                .isNotEqualTo(user.getPasswordHash());

        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.getId().toString()));
    }

    @Test
    void neverAuthenticatesByComparingAStoredPlaintextPassword() throws Exception {
        userRepository.saveAndFlush(new User(
                "unsafe@example.com",
                "Plaintext pass 123!",
                "Unsafe User"
        ));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"unsafe@example.com","password":"Plaintext pass 123!"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsDuplicateEmails() throws Exception {
        register("Ada Lovelace", "ada@example.com", "First pass 1!");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Another Ada","email":"ADA@example.com","password":"Another pass 2!"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void loginReplacesTheExistingSessionIdentity() throws Exception {
        MockHttpSession adaSession = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");
        String adaSessionId = adaSession.getId();
        register("Grace Hopper", "grace@example.com", "Grace pass 123!");

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .session(adaSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"grace@example.com","password":"Grace pass 123!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("grace@example.com"))
                .andReturn();

        MockHttpSession graceSession = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(graceSession.getId()).isNotEqualTo(adaSessionId);

        mockMvc.perform(get("/api/auth/me").session(graceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("grace@example.com"));
    }

    @Test
    void updatesTheAuthenticatedUsersNameAndEmail() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");

        mockMvc.perform(patch("/api/auth/me")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ada King","email":"ada.king@example.com"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ada King"))
                .andExpect(jsonPath("$.email").value("ada.king@example.com"));

        User user = userRepository.findByEmailIgnoreCase("ada.king@example.com").orElseThrow();
        assertThat(user.getName()).isEqualTo("Ada King");
    }

    @Test
    void rejectsProfileRequestsWithoutAnAuthenticatedSession() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/auth/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ada King"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changesPasswordAfterVerifyingTheCurrentPassword() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Old pass 123!");

        mockMvc.perform(patch("/api/auth/password")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"Old pass 123!","newPassword":"New pass 456!"}
                                """))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ada@example.com","password":"Old pass 123!"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ada@example.com","password":"New pass 456!"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsPasswordChangeWithAnIncorrectCurrentPassword() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Old pass 123!");

        mockMvc.perform(patch("/api/auth/password")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"Wrong pass 999!","newPassword":"New pass 456!"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void logsOutAndInvalidatesTheCurrentSession() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");

        mockMvc.perform(post("/api/auth/logout").session(session))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deletesTheAuthenticatedAccountAfterPasswordConfirmation() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");
        User user = userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow();

        mockMvc.perform(delete("/api/auth/me")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"Ada pass 123!"}
                                """))
                .andExpect(status().isNoContent());

        assertThat(userRepository.existsById(user.getId())).isFalse();

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ada@example.com","password":"Ada pass 123!"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsAccountDeletionWithAnIncorrectPassword() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");

        mockMvc.perform(delete("/api/auth/me")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"Wrong pass 999!"}
                                """))
                .andExpect(status().isBadRequest());

        assertThat(userRepository.findByEmailIgnoreCase("ada@example.com")).isPresent();

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsAccountDeletionWithoutAnAuthenticatedSession() throws Exception {
        mockMvc.perform(delete("/api/auth/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"Ada pass 123!"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    private MockHttpSession register(String name, String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","email":"%s","password":"%s"}
                                """.formatted(name, email, password)))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}

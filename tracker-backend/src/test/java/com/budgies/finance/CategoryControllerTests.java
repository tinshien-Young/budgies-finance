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
import com.budgies.finance.category.model.CategoryType;
import com.budgies.finance.category.repository.CategoryRepository;
import com.budgies.finance.goal.repository.GoalRepository;
import com.budgies.finance.transaction.model.FinancialTransaction;
import com.budgies.finance.transaction.model.TransactionSource;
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

import java.util.List;
import java.util.UUID;
import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CategoryControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccountRepository accountRepository;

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
    void clearCustomCategoriesAndUsers() {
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
    void listsDefaultCategoriesAndTheirBillsSubcategories() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");

        MvcResult result = mockMvc.perform(get("/api/categories").session(session))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode categories = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(categories).hasSize(14);

        JsonNode food = categoryWithName(categories, "Food");
        JsonNode entertainment = categoryWithName(categories, "Entertainment");
        JsonNode bills = categoryWithName(categories, "Bills");
        assertThat(food.path("isDefault").asBoolean()).isTrue();
        assertThat(entertainment.path("isDefault").asBoolean()).isTrue();
        assertThat(bills.path("type").asText()).isEqualTo("expense");

        assertDefaultChild(categories, "Rent", bills.path("id").asText());
        assertDefaultChild(categories, "Electricity", bills.path("id").asText());
        assertDefaultChild(categories, "Wifi", bills.path("id").asText());
    }

    @Test
    void requiresAuthenticationForEveryCategoryMethod() throws Exception {
        UUID categoryId = UUID.randomUUID();

        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/categories/{categoryId}", categoryId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Private\",\"type\":\"expense\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/categories/{categoryId}", categoryId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Changed\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/categories/{categoryId}", categoryId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createsACustomCategoryNestedUnderADefaultCategory() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");
        Category bills = defaultCategory("Bills");

        MvcResult result = mockMvc.perform(post("/api/categories")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Dining out","type":"expense","parentCategoryId":"%s"}
                                """.formatted(bills.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Dining out"))
                .andExpect(jsonPath("$.type").value("expense"))
                .andExpect(jsonPath("$.isDefault").value(false))
                .andExpect(jsonPath("$.parentCategoryId").value(bills.getId().toString()))
                .andReturn();

        UUID categoryId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).path("id").asText());
        Category category = categoryRepository.findById(categoryId).orElseThrow();
        assertThat(category.isDefaultCategory()).isFalse();
        assertThat(categoryRepository.findByParentCategory_Id(bills.getId()))
                .extracting(Category::getId)
                .contains(categoryId);
    }

    @Test
    void getsOneDefaultOrOwnedCategoryById() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");
        User user = userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow();
        Category customCategory = categoryRepository.saveAndFlush(
                new Category(user, null, "Salary", CategoryType.income, false)
        );

        mockMvc.perform(get("/api/categories/{categoryId}", defaultCategory("Food").getId()).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Food"))
                .andExpect(jsonPath("$.isDefault").value(true));

        mockMvc.perform(get("/api/categories/{categoryId}", customCategory.getId()).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Salary"))
                .andExpect(jsonPath("$.type").value("income"))
                .andExpect(jsonPath("$.isDefault").value(false));
    }

    @Test
    void updatesAndDeletesTheAuthenticatedUsersCustomCategory() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");
        User user = userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow();
        Category parentCategory = categoryRepository.saveAndFlush(
                new Category(user, defaultCategory("Bills"), "Dining", CategoryType.expense, false)
        );
        Category childCategory = categoryRepository.saveAndFlush(
                new Category(user, parentCategory, "Coffee", CategoryType.expense, false)
        );

        mockMvc.perform(patch("/api/categories/{categoryId}", parentCategory.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Dining out","type":"income","parentCategoryId":null}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Dining out"))
                .andExpect(jsonPath("$.type").value("income"))
                .andExpect(jsonPath("$.parentCategoryId").doesNotExist());

        mockMvc.perform(delete("/api/categories/{categoryId}", parentCategory.getId()).session(session))
                .andExpect(status().isNoContent());

        assertThat(categoryRepository.findById(parentCategory.getId())).isEmpty();
        Category remainingChild = categoryRepository.findById(childCategory.getId()).orElseThrow();
        assertThat(remainingChild.getParentCategory()).isNull();
    }

    @Test
    void deletingACategoryKeepsItsTransactionsAndClearsTheirCategory() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");
        User user = userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow();
        Category category = categoryRepository.saveAndFlush(
                new Category(user, null, "Transport", CategoryType.expense, false)
        );
        Account account = accountRepository.saveAndFlush(new Account(user, "Everyday", AccountType.MANUAL, "AUD"));
        FinancialTransaction transaction = transactionRepository.saveAndFlush(new FinancialTransaction(
                account,
                category,
                new BigDecimal("-4.80"),
                "Bus fare",
                LocalDate.of(2026, 9, 1),
                TransactionSource.MANUAL
        ));

        mockMvc.perform(delete("/api/categories/{categoryId}", category.getId()).session(session))
                .andExpect(status().isNoContent());

        assertThat(categoryRepository.findById(category.getId())).isEmpty();
        assertThat(transactionRepository.findById(transaction.getId()).orElseThrow().getCategory()).isNull();
    }

    @Test
    void rejectsChangingTheTypeOfACategoryUsedByTransactions() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");
        User user = userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow();
        Category category = categoryRepository.saveAndFlush(
                new Category(user, null, "Transport", CategoryType.expense, false)
        );
        Account account = accountRepository.saveAndFlush(new Account(user, "Everyday", AccountType.MANUAL, "AUD"));
        transactionRepository.saveAndFlush(new FinancialTransaction(
                account,
                category,
                new BigDecimal("-4.80"),
                "Bus fare",
                LocalDate.of(2026, 9, 1),
                TransactionSource.MANUAL
        ));

        mockMvc.perform(patch("/api/categories/{categoryId}", category.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"income\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Category type cannot be changed while the category is used by transactions."));

        assertThat(categoryRepository.findById(category.getId()).orElseThrow().getType())
                .isEqualTo(CategoryType.expense);
    }

    @Test
    void preventsChangesToDefaultCategories() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");
        Category food = defaultCategory("Food");

        mockMvc.perform(patch("/api/categories/{categoryId}", food.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Groceries\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/categories/{categoryId}", food.getId()).session(session))
                .andExpect(status().isForbidden());

        Category unchangedFood = categoryRepository.findById(food.getId()).orElseThrow();
        assertThat(unchangedFood.getName()).isEqualTo("Food");
        assertThat(unchangedFood.isDefaultCategory()).isTrue();
    }

    @Test
    void preventsUsersFromChangingAnotherUsersCustomCategory() throws Exception {
        MockHttpSession ownerSession = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");
        User owner = userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow();
        Category category = categoryRepository.saveAndFlush(
                new Category(owner, null, "Personal", CategoryType.expense, false)
        );
        MockHttpSession otherUserSession = register("Grace Hopper", "grace@example.com", "Grace pass 123!");

        mockMvc.perform(get("/api/categories/{categoryId}", category.getId()).session(otherUserSession))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/categories/{categoryId}", category.getId())
                        .session(otherUserSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Changed\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/categories/{categoryId}", category.getId()).session(otherUserSession))
                .andExpect(status().isForbidden());

        assertThat(categoryRepository.findById(category.getId())).isPresent();
        assertThat(ownerSession).isNotNull();
    }

    @Test
    void requiresATypeForCustomCategories() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");

        mockMvc.perform(post("/api/categories")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Untyped\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsDuplicateNamesForTheSameUserIgnoringCase() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");
        User user = userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow();
        Category existingCategory = categoryRepository.saveAndFlush(
                new Category(user, null, "Dining Out", CategoryType.expense, false)
        );
        Category otherCategory = categoryRepository.saveAndFlush(
                new Category(user, null, "Transport", CategoryType.expense, false)
        );

        mockMvc.perform(post("/api/categories")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  dining out  \",\"type\":\"expense\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A category with this name already exists."));

        mockMvc.perform(patch("/api/categories/{categoryId}", otherCategory.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"DINING OUT\"}"))
                .andExpect(status().isConflict());

        assertThat(categoryRepository.findById(existingCategory.getId())).isPresent();
        assertThat(categoryRepository.findById(otherCategory.getId()).orElseThrow().getName()).isEqualTo("Transport");
    }

    @Test
    void enforcesCategoryNameLengthBoundaries() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada@example.com", "Ada pass 123!");
        String maximumName = "a".repeat(100);

        mockMvc.perform(post("/api/categories")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"type\":\"expense\"}".formatted(maximumName)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/categories")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"type\":\"expense\"}".formatted("b".repeat(101))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Category name must be at most 100 characters."));
    }

    @Test
    void rejectsUpdatesWithNoFieldsProvided() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada.nochange@example.com", "Ada pass 123!");
        User user = userRepository.findByEmailIgnoreCase("ada.nochange@example.com").orElseThrow();
        Category category = categoryRepository.saveAndFlush(
                new Category(user, null, "Personal", CategoryType.expense, false)
        );

        mockMvc.perform(patch("/api/categories/{categoryId}", category.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Provide a name, type, or parent category to update."));
    }

    @Test
    void allowsRenamingACategoryUsedByTransactionsWithoutChangingItsType() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada.rename@example.com", "Ada pass 123!");
        User user = userRepository.findByEmailIgnoreCase("ada.rename@example.com").orElseThrow();
        Category category = categoryRepository.saveAndFlush(
                new Category(user, null, "Transport", CategoryType.expense, false)
        );
        Account account = accountRepository.saveAndFlush(new Account(user, "Everyday", AccountType.MANUAL, "AUD"));
        transactionRepository.saveAndFlush(new FinancialTransaction(
                account, category, new BigDecimal("-4.80"), "Bus fare", LocalDate.of(2026, 9, 1), TransactionSource.MANUAL
        ));

        mockMvc.perform(patch("/api/categories/{categoryId}", category.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Public transport\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Public transport"))
                .andExpect(jsonPath("$.type").value("expense"));
    }

    @Test
    void rejectsUpdatingOrDeletingACategoryThatDoesNotExist() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada.missing@example.com", "Ada pass 123!");
        UUID randomId = UUID.randomUUID();

        mockMvc.perform(patch("/api/categories/{categoryId}", randomId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Whatever\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Category was not found."));

        mockMvc.perform(delete("/api/categories/{categoryId}", randomId).session(session))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsAssigningANonexistentOrInaccessibleParentCategory() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada.parent@example.com", "Ada pass 123!");
        User user = userRepository.findByEmailIgnoreCase("ada.parent@example.com").orElseThrow();
        Category category = categoryRepository.saveAndFlush(
                new Category(user, null, "Transport", CategoryType.expense, false)
        );

        mockMvc.perform(patch("/api/categories/{categoryId}", category.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentCategoryId\":\"%s\"}".formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parent category was not found."));

        MockHttpSession otherSession = register("Grace Hopper", "grace.parent@example.com", "Grace pass 123!");
        User otherUser = userRepository.findByEmailIgnoreCase("grace.parent@example.com").orElseThrow();
        Category othersCategory = categoryRepository.saveAndFlush(
                new Category(otherUser, null, "Private", CategoryType.expense, false)
        );

        mockMvc.perform(patch("/api/categories/{categoryId}", category.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentCategoryId\":\"%s\"}".formatted(othersCategory.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parent category is not available to this user."));

        assertThat(otherSession).isNotNull();
    }

    @Test
    void preventsNestingACategoryUnderItselfOrADescendant() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada.cycle@example.com", "Ada pass 123!");
        User user = userRepository.findByEmailIgnoreCase("ada.cycle@example.com").orElseThrow();
        Category self = categoryRepository.saveAndFlush(new Category(user, null, "Self", CategoryType.expense, false));

        mockMvc.perform(patch("/api/categories/{categoryId}", self.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentCategoryId\":\"%s\"}".formatted(self.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("A category cannot be nested under itself or one of its descendants."));

        Category categoryA = categoryRepository.saveAndFlush(new Category(user, null, "A", CategoryType.expense, false));
        Category categoryB = categoryRepository.saveAndFlush(
                new Category(user, categoryA, "B", CategoryType.expense, false)
        );
        categoryA.update(categoryA.getName(), categoryA.getType(), categoryB);
        categoryRepository.saveAndFlush(categoryA);
        Category categoryC = categoryRepository.saveAndFlush(new Category(user, null, "C", CategoryType.expense, false));

        mockMvc.perform(patch("/api/categories/{categoryId}", categoryC.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentCategoryId\":\"%s\"}".formatted(categoryA.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Category hierarchy contains a cycle."));
    }

    @Test
    void rejectsCategoryCreationWhenTheAuthenticatedUserNoLongerExists() throws Exception {
        MockHttpSession session = register("Ghost User", "ada.ghost@example.com", "Ghost pass 123!");
        userRepository.deleteAll();

        mockMvc.perform(post("/api/categories")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Whatever\",\"type\":\"expense\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication is required."));
    }

    @Test
    void rejectsBlankNamesWhenUpdatingACategory() throws Exception {
        MockHttpSession session = register("Ada Lovelace", "ada.blankname@example.com", "Ada pass 123!");
        User user = userRepository.findByEmailIgnoreCase("ada.blankname@example.com").orElseThrow();
        Category category = categoryRepository.saveAndFlush(
                new Category(user, null, "Transport", CategoryType.expense, false)
        );

        mockMvc.perform(patch("/api/categories/{categoryId}", category.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Category name is required."));
    }

    private Category defaultCategory(String name) {
        return categoryRepository.findByDefaultCategoryTrueAndNameAndParentCategoryIsNull(name).orElseThrow();
    }

    private void assertDefaultChild(JsonNode categories, String name, String parentCategoryId) {
        JsonNode category = categoryWithName(categories, name);
        assertThat(category.path("isDefault").asBoolean()).isTrue();
        assertThat(category.path("parentCategoryId").asText()).isEqualTo(parentCategoryId);
    }

    private JsonNode categoryWithName(JsonNode categories, String name) {
        for (JsonNode category : categories) {
            if (name.equals(category.path("name").asText())) {
                return category;
            }
        }
        throw new AssertionError("Category not found: " + name);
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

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TransactionControllerTests {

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

    @Test
    void createsManualTransactionAndUpdatesItsAccountBalance() throws Exception {
        MockHttpSession session = register("ada@example.com");
        User user = userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow();
        Category category = categoryRepository.save(new Category(user, "Groceries", CategoryType.expense));

        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": -42.35,
                                  "description": "Weekly groceries",
                                  "transactionDate": "2026-08-24",
                                  "categoryId": "%s",
                                  "accountName": "Everyday",
                                  "currency": "aud"
                                }
                                """.formatted(category.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(-42.35))
                .andExpect(jsonPath("$.source").value("manual"))
                .andExpect(jsonPath("$.accountName").value("Everyday"))
                .andExpect(jsonPath("$.categoryName").value("Groceries"));

        Account account = accountRepository.findAll().get(0);
        assertThat(account.getBalance()).isEqualByComparingTo("-42.35");

        mockMvc.perform(get("/api/transactions").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].description").value("Weekly groceries"));

        UUID transactionId = transactionRepository.findAll().get(0).getId();
        mockMvc.perform(get("/api/transactions/{transactionId}", transactionId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(transactionId.toString()))
                .andExpect(jsonPath("$.description").value("Weekly groceries"));
    }

    @Test
    void rejectsAnotherUsersCategoryAndKeepsTheirTransactionsPrivate() throws Exception {
        MockHttpSession firstSession = register("first@example.com");
        User firstUser = userRepository.findByEmailIgnoreCase("first@example.com").orElseThrow();
        Category firstUsersCategory = categoryRepository.save(new Category(firstUser, "Private", CategoryType.expense));

        MockHttpSession secondSession = register("second@example.com");
        mockMvc.perform(post("/api/transactions")
                        .session(secondSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": -10,
                                  "description": "Should fail",
                                  "transactionDate": "2026-08-24",
                                  "categoryId": "%s",
                                  "accountName": "Manual"
                                }
                                """.formatted(firstUsersCategory.getId())))
                .andExpect(status().isBadRequest());

        createManual(firstSession, "First user's transaction");
        UUID privateTransactionId = transactionRepository.findAll().get(0).getId();
        mockMvc.perform(get("/api/transactions").session(secondSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(get("/api/transactions/{transactionId}", privateTransactionId).session(secondSession))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/transactions/{transactionId}", privateTransactionId)
                        .session(secondSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Changed\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/transactions/{transactionId}", privateTransactionId).session(secondSession))
                .andExpect(status().isNotFound());
    }

    @Test
    void importsHeaderlessBankCsvAndUsesStatementBalance() throws Exception {
        MockHttpSession session = register("importer@example.com");
        MockMultipartFile file = csv("statement.csv", """
                21/08/2026,"-7.63","TFNSW OPAL FARE","+2540.00"
                20/08/2026,"+120.00","Salary","+2547.63"
                """);

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(file)
                        .param("accountName", "CommBank")
                        .param("currency", "AUD")
                        .session(session))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.importedCount").value(2))
                .andExpect(jsonPath("$.accountName").value("CommBank"));

        assertThat(transactionRepository.count()).isEqualTo(2);
        assertThat(accountRepository.findAll().get(0).getBalance()).isEqualByComparingTo("2540.00");
        assertThat(transactionRepository.findAll()).allMatch(transaction -> TransactionSource.IMPORT == transaction.getSource());
    }

    @Test
    void rejectsTheWholeCsvWhenAnyRowIsInvalid() throws Exception {
        MockHttpSession session = register("rollback@example.com");
        MockMultipartFile file = csv("broken.csv", """
                Date,Amount,Description,Category
                2026-08-21,-7.63,Valid row,New CSV Category
                not-a-date,-5.00,Invalid row,Other Category
                """);

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(file)
                        .param("accountName", "Import")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("CSV row 3: date must use YYYY-MM-DD or DD/MM/YYYY."));

        assertThat(transactionRepository.count()).isZero();
        assertThat(accountRepository.count()).isZero();
        assertThat(categoryRepository.findByDefaultCategoryFalse()).isEmpty();
    }

    @Test
    void exportsOnlyTheCurrentUsersTransactionsAsEscapedCsv() throws Exception {
        MockHttpSession firstSession = register("exporter@example.com");
        createManual(firstSession, "Coffee, lunch");

        MockHttpSession secondSession = register("other@example.com");
        createManual(secondSession, "Private purchase");

        MvcResult result = mockMvc.perform(get("/api/transactions/export").session(firstSession))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("transactions-")))
                .andReturn();

        String csv = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).startsWith("\uFEFFDate,Amount,Description,Account,Category,Source");
        assertThat(csv).contains("\"Coffee, lunch\"");
        assertThat(csv).doesNotContain("Private purchase");
    }

    @Test
    void requiresAuthenticationForTransactionOperations() throws Exception {
        UUID transactionId = UUID.randomUUID();

        mockMvc.perform(get("/api/transactions"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/transactions/{transactionId}", transactionId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": -1,
                                  "description": "Anonymous",
                                  "transactionDate": "2026-09-02",
                                  "accountName": "Wallet"
                                }
                                """))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/transactions/{transactionId}", transactionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Changed\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/transactions/{transactionId}", transactionId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/transactions/export"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updatesAndDeletesAManualTransactionWhileKeepingAccountBalancesCorrect() throws Exception {
        MockHttpSession session = register("editor@example.com");
        User user = userRepository.findByEmailIgnoreCase("editor@example.com").orElseThrow();
        Category category = categoryRepository.saveAndFlush(
                new Category(user, "Dining", CategoryType.expense)
        );

        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": -10.00,
                                  "description": "Lunch",
                                  "transactionDate": "2026-09-01",
                                  "categoryId": "%s",
                                  "accountName": "Wallet"
                                }
                                """.formatted(category.getId())))
                .andExpect(status().isCreated());

        FinancialTransaction transaction = transactionRepository.findAll().get(0);
        Account oldAccount = accountRepository.findFirstByUser_IdAndNameIgnoreCaseOrderById(
                user.getId(), "Wallet"
        ).orElseThrow();
        Account newAccount = accountRepository.saveAndFlush(
                new Account(user, "Savings", AccountType.MANUAL, "AUD")
        );

        mockMvc.perform(patch("/api/transactions/{transactionId}", transaction.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": -25.25,
                                  "description": "Dinner",
                                  "transactionDate": "2026-09-02",
                                  "categoryId": null,
                                  "accountId": "%s"
                                }
                                """.formatted(newAccount.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(-25.25))
                .andExpect(jsonPath("$.description").value("Dinner"))
                .andExpect(jsonPath("$.transactionDate").value("2026-09-02"))
                .andExpect(jsonPath("$.accountId").value(newAccount.getId().toString()))
                .andExpect(jsonPath("$.categoryId").doesNotExist());

        assertThat(accountRepository.findById(oldAccount.getId()).orElseThrow().getBalance())
                .isEqualByComparingTo("0.00");
        assertThat(accountRepository.findById(newAccount.getId()).orElseThrow().getBalance())
                .isEqualByComparingTo("-25.25");

        mockMvc.perform(delete("/api/transactions/{transactionId}", transaction.getId()).session(session))
                .andExpect(status().isNoContent());

        assertThat(transactionRepository.findById(transaction.getId())).isEmpty();
        assertThat(accountRepository.findById(newAccount.getId()).orElseThrow().getBalance())
                .isEqualByComparingTo("0.00");
    }

    @Test
    void validatesManualTransactionUpdatesWithoutChangingStoredData() throws Exception {
        MockHttpSession session = register("update.validation@example.com");
        User user = userRepository.findByEmailIgnoreCase("update.validation@example.com").orElseThrow();
        Category expenseCategory = categoryRepository.saveAndFlush(
                new Category(user, "Food", CategoryType.expense)
        );

        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": -10,
                                  "description": "Original",
                                  "transactionDate": "2026-09-02",
                                  "categoryId": "%s",
                                  "accountName": "Wallet"
                                }
                                """.formatted(expenseCategory.getId())))
                .andExpect(status().isCreated());

        FinancialTransaction transaction = transactionRepository.findAll().get(0);

        mockMvc.perform(patch("/api/transactions/{transactionId}", transaction.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/transactions/{transactionId}", transaction.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Amount must not be zero."));

        mockMvc.perform(patch("/api/transactions/{transactionId}", transaction.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":10}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Category type does not match the transaction amount."));

        mockMvc.perform(patch("/api/transactions/{transactionId}", transaction.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Description is required."));

        mockMvc.perform(patch("/api/transactions/{transactionId}", transaction.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"%s\"}".formatted("x".repeat(2000))))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/transactions/{transactionId}", transaction.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"%s\"}".formatted("x".repeat(2001))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Description is too long."));

        FinancialTransaction unchangedTransaction = transactionRepository.findById(transaction.getId()).orElseThrow();
        assertThat(unchangedTransaction.getAmount()).isEqualByComparingTo("-10.00");
        assertThat(unchangedTransaction.getDescription()).hasSize(2000);
        assertThat(accountRepository.findAll().get(0).getBalance()).isEqualByComparingTo("-10.00");
    }

    @Test
    void keepsImportedTransactionsReadOnly() throws Exception {
        MockHttpSession session = register("readonly.import@example.com");
        MockMultipartFile file = csv("import.csv", "2026-09-02,-7.63,Train fare\n");

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(file)
                        .param("accountName", "Imported")
                        .session(session))
                .andExpect(status().isCreated());

        FinancialTransaction transaction = transactionRepository.findAll().get(0);
        mockMvc.perform(patch("/api/transactions/{transactionId}", transaction.getId())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Changed\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Only manual transactions can be changed or deleted individually."));

        mockMvc.perform(delete("/api/transactions/{transactionId}", transaction.getId()).session(session))
                .andExpect(status().isConflict());

        assertThat(transactionRepository.count()).isEqualTo(1);
        assertThat(accountRepository.findAll().get(0).getBalance()).isEqualByComparingTo("-7.63");
    }

    @Test
    void reusesAnAccountNameIgnoringCaseAndAccumulatesItsBalance() throws Exception {
        MockHttpSession session = register("accounts@example.com");

        createManual(session, "First purchase", "-8.50", "Wallet");
        createManual(session, "Second purchase", "-3.25", "wallet");

        assertThat(accountRepository.count()).isEqualTo(1);
        Account account = accountRepository.findAll().get(0);
        assertThat(account.getName()).isEqualTo("Wallet");
        assertThat(account.getBalance()).isEqualByComparingTo("-11.75");
    }

    @Test
    void optionsContainOnlyGlobalAndCurrentUsersData() throws Exception {
        Category globalCategory = categoryRepository
                .findByDefaultCategoryTrueAndNameAndParentCategoryIsNull("Bills")
                .orElseThrow();

        MockHttpSession firstSession = register("options@example.com");
        User firstUser = userRepository.findByEmailIgnoreCase("options@example.com").orElseThrow();
        Category ownCategory = categoryRepository.save(new Category(firstUser, "Groceries", CategoryType.expense));
        createManual(firstSession, "Visible transaction", "-4.00", "Visible account");

        MockHttpSession otherSession = register("hidden@example.com");
        User otherUser = userRepository.findByEmailIgnoreCase("hidden@example.com").orElseThrow();
        categoryRepository.save(new Category(otherUser, "Hidden category", CategoryType.expense));
        createManual(otherSession, "Hidden transaction", "-5.00", "Hidden account");

        mockMvc.perform(get("/api/transactions/options").session(firstSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts.length()").value(1))
                .andExpect(jsonPath("$.accounts[0].name").value("Visible account"))
                .andExpect(jsonPath("$.categories.length()").value(15))
                .andExpect(jsonPath("$.categories[?(@.id == '%s')].name".formatted(globalCategory.getId()))
                        .value("Bills"))
                .andExpect(jsonPath("$.categories[?(@.id == '%s')].name".formatted(ownCategory.getId()))
                        .value("Groceries"))
                .andExpect(jsonPath("$.categories[?(@.name == 'Hidden category')]").isEmpty());
    }

    @Test
    void importsExportStyleCsvWithBomAndPreservesCategories() throws Exception {
        MockHttpSession session = register("roundtrip@example.com");
        MockMultipartFile file = csv("export.csv", """
                \uFEFFDate,Amount,Description,Account,Category,Source
                2026-08-21,-10.00,"Coffee, lunch",Original account,Food,manual
                2026-08-20,100.00,Salary,Original account,Income,manual
                """);

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(file)
                        .param("accountName", "Round trip")
                        .session(session))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.importedCount").value(2));

        assertThat(accountRepository.findAll().get(0).getBalance()).isEqualByComparingTo("90.00");
        assertThat(transactionRepository.findAll())
                .extracting(transaction -> transaction.getDescription())
                .containsExactlyInAnyOrder("Coffee, lunch", "Salary");
        mockMvc.perform(get("/api/transactions").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].categoryName").value("Food"))
                .andExpect(jsonPath("$[1].categoryName").value("Income"));
    }

    @Test
    void rejectsZeroAmountsAndCategoryTypeMismatchesWithoutWritingData() throws Exception {
        MockHttpSession session = register("validation@example.com");
        User user = userRepository.findByEmailIgnoreCase("validation@example.com").orElseThrow();
        Category expenseCategory = categoryRepository.save(new Category(user, "Food", CategoryType.expense));

        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 0,
                                  "description": "Zero",
                                  "transactionDate": "2026-08-24",
                                  "accountName": "Manual"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Amount must not be zero."));

        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 20,
                                  "description": "Income with expense category",
                                  "transactionDate": "2026-08-24",
                                  "categoryId": "%s",
                                  "accountName": "Manual"
                                }
                                """.formatted(expenseCategory.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Category type does not match the transaction amount."));

        assertThat(transactionRepository.count()).isZero();
        assertThat(accountRepository.count()).isZero();
    }

    @Test
    void rejectsInvalidCsvFilesBeforeParsing() throws Exception {
        MockHttpSession session = register("invalidcsv@example.com");

        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.csv", "text/csv", new byte[0]);
        mockMvc.perform(multipart("/api/transactions/import")
                        .file(emptyFile)
                        .param("accountName", "Import")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Choose a CSV file to import."));

        MockMultipartFile oversizedFile = new MockMultipartFile(
                "file", "big.csv", "text/csv", new byte[6 * 1024 * 1024]
        );
        mockMvc.perform(multipart("/api/transactions/import")
                        .file(oversizedFile)
                        .param("accountName", "Import")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("CSV file must be 5 MB or smaller."));

        MockMultipartFile wrongExtension = csv("statement.txt", "2026-09-02,-7.63,Train fare\n");
        mockMvc.perform(multipart("/api/transactions/import")
                        .file(wrongExtension)
                        .param("accountName", "Import")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Only CSV files can be imported."));

        assertThat(transactionRepository.count()).isZero();
    }

    @Test
    void skipsBlankLinesWithinAnOtherwiseValidCsv() throws Exception {
        MockHttpSession session = register("blankline@example.com");
        MockMultipartFile file = csv("with-blanks.csv", """
                2026-09-01,-5.00,Coffee
                  ,   ,
                2026-09-02,10.00,Salary
                """);

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(file)
                        .param("accountName", "Blanks")
                        .session(session))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.importedCount").value(2));

        assertThat(transactionRepository.count()).isEqualTo(2);
    }

    @Test
    void rejectsCsvRowsWithTooFewColumns() throws Exception {
        MockHttpSession session = register("shortrow@example.com");
        MockMultipartFile file = csv("short.csv", "2026-09-01,-5.00\n");

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(file)
                        .param("accountName", "Import")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("CSV row 1: expected date, amount and description."));

        assertThat(transactionRepository.count()).isZero();
    }

    @Test
    void rejectsCsvFilesExceedingTheRowLimit() throws Exception {
        MockHttpSession session = register("bigcsv@example.com");
        StringBuilder content = new StringBuilder();
        for (int i = 0; i < 10_001; i++) {
            content.append("2026-01-01,-1.00,Row ").append(i).append('\n');
        }
        MockMultipartFile file = csv("huge.csv", content.toString());

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(file)
                        .param("accountName", "Import")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("CSV can contain at most 10,000 transactions."));

        assertThat(transactionRepository.count()).isZero();
    }

    @Test
    void rejectsCsvRowsWithInvalidDescriptions() throws Exception {
        MockHttpSession session = register("baddesc@example.com");

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(csv("blank-description.csv", "2026-09-01,-5.00,   \n"))
                        .param("accountName", "Import")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("CSV row 1: description is required."));

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(csv("long-description.csv", "2026-09-01,-5.00,%s\n".formatted("x".repeat(2001))))
                        .param("accountName", "Import")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("CSV row 1: description is too long."));

        assertThat(transactionRepository.count()).isZero();
    }

    @Test
    void rejectsCsvRowsWithInvalidAmounts() throws Exception {
        MockHttpSession session = register("badamount@example.com");

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(csv("blank-amount.csv", "2026-09-01, ,Coffee\n"))
                        .param("accountName", "Import")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("CSV row 1: amount is required."));

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(csv("garbage-amount.csv", "2026-09-01,abc,Coffee\n"))
                        .param("accountName", "Import")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("CSV row 1: amount is not a valid number."));

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(csv("zero-amount.csv", "2026-09-01,0,Coffee\n"))
                        .param("accountName", "Import")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("CSV row 1: amount must not be zero."));

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(csv("huge-amount.csv", "2026-09-01,123456789012345,Coffee\n"))
                        .param("accountName", "Import")
                        .session(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("CSV row 1: amount is too large."));

        assertThat(transactionRepository.count()).isZero();
    }

    @Test
    void rejectsManualTransactionsWithAmountsThatAreTooLarge() throws Exception {
        MockHttpSession session = register("hugeamount@example.com");

        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 123456789012345,
                                  "description": "Too large",
                                  "transactionDate": "2026-09-02",
                                  "accountName": "Wallet"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Amount is too large."));

        assertThat(transactionRepository.count()).isZero();
    }

    @Test
    void parsesAccountingStyleNegativeAmountsAndStatementBalances() throws Exception {
        MockHttpSession session = register("parens@example.com");
        MockMultipartFile file = csv("parens.csv", "2026-09-01,(50.00),Refund reversal,(10.00)\n");

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(file)
                        .param("accountName", "Parens")
                        .session(session))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.importedCount").value(1));

        assertThat(transactionRepository.findAll().get(0).getAmount()).isEqualByComparingTo("-50.00");
        assertThat(accountRepository.findAll().get(0).getBalance()).isEqualByComparingTo("-10.00");
    }

    @Test
    void treatsBlankStatementBalanceColumnAsAbsent() throws Exception {
        MockHttpSession session = register("blankbalance@example.com");
        MockMultipartFile file = csv("blank-balance.csv", "2026-09-01,-5.00,Coffee, \n");

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(file)
                        .param("accountName", "Blank balance")
                        .session(session))
                .andExpect(status().isCreated());

        assertThat(accountRepository.findAll().get(0).getBalance()).isEqualByComparingTo("-5.00");
    }

    @Test
    void treatsUnparsableStatementBalanceColumnAsAbsent() throws Exception {
        MockHttpSession session = register("garbagebalance@example.com");
        MockMultipartFile file = csv("garbage-balance.csv", "2026-09-01,-5.00,Coffee,N/A\n");

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(file)
                        .param("accountName", "Garbage balance")
                        .session(session))
                .andExpect(status().isCreated());

        assertThat(accountRepository.findAll().get(0).getBalance()).isEqualByComparingTo("-5.00");
    }

    @Test
    void treatsOverlyPreciseStatementBalanceAsAbsent() throws Exception {
        MockHttpSession session = register("hugebalance@example.com");
        MockMultipartFile file = csv("huge-balance.csv", "2026-09-01,-5.00,Coffee,123456789012345.00\n");

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(file)
                        .param("accountName", "Huge balance")
                        .session(session))
                .andExpect(status().isCreated());

        assertThat(accountRepository.findAll().get(0).getBalance()).isEqualByComparingTo("-5.00");
    }

    @Test
    void recognizesAlternateCsvHeaderSpellingsAndRejectsHeaderOnlyFiles() throws Exception {
        MockHttpSession session = register("altheader@example.com");
        MockMultipartFile file = csv("alt-header.csv", """
                Transaction Date,Amount,Details
                2026-09-01,-5.00,Coffee
                """);

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(file)
                        .param("accountName", "Alt header")
                        .session(session))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.importedCount").value(1));

        MockHttpSession secondSession = register("headeronly@example.com");
        MockMultipartFile headerOnly = csv("header-only.csv", "Date,Amount,Description\n");
        mockMvc.perform(multipart("/api/transactions/import")
                        .file(headerOnly)
                        .param("accountName", "Header only")
                        .session(secondSession))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("CSV file contains no transactions."));
    }

    @Test
    void exportsCategoryNamesForCategorizedTransactions() throws Exception {
        MockHttpSession session = register("exportcategory@example.com");
        User user = userRepository.findByEmailIgnoreCase("exportcategory@example.com").orElseThrow();
        Category category = categoryRepository.saveAndFlush(new Category(user, "Groceries", CategoryType.expense));

        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": -12.50,
                                  "description": "Weekly shop",
                                  "transactionDate": "2026-09-02",
                                  "categoryId": "%s",
                                  "accountName": "Everyday"
                                }
                                """.formatted(category.getId())))
                .andExpect(status().isCreated());

        MvcResult result = mockMvc.perform(get("/api/transactions/export").session(session))
                .andExpect(status().isOk())
                .andReturn();

        String csv = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).contains("Groceries");
    }

    @Test
    void importsBothExampleFilesAndAllowsCategoryChangesWithoutChangingBalance() throws Exception {
        for (String filename : java.util.List.of("CSVData_example.csv", "CSVData_example_with_categories.csv")) {
            MockHttpSession session = register(filename + "@example.com");
            byte[] content = java.nio.file.Files.readAllBytes(java.nio.file.Path.of("..", filename));
            mockMvc.perform(multipart("/api/transactions/import")
                            .file(new MockMultipartFile("file", filename, "text/csv", content))
                            .param("accountName", filename).session(session))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.importedCount").value(40));
            User user = userRepository.findByEmailIgnoreCase(filename + "@example.com").orElseThrow();
            var imported = transactionRepository.findAllByAccountUserIdOrderByTransactionDateDescCreatedAtDesc(user.getId())
                    .stream().map(tx -> transactionRepository.findByIdAndAccountUserId(tx.getId(), user.getId()).orElseThrow()).toList();
            if (filename.contains("with_categories")) {
                assertThat(imported).allMatch(tx -> tx.getCategory() != null
                        && tx.getCategory().getType() == (tx.getAmount().signum() > 0 ? CategoryType.income : CategoryType.expense));
            } else {
                assertThat(imported).allMatch(tx -> tx.getCategory() == null);
            }
            FinancialTransaction tx = imported.get(0);
            Category transport = categoryRepository.findByDefaultCategoryTrueAndNameAndParentCategoryIsNull("Transport").orElseThrow();
            mockMvc.perform(patch("/api/transactions/{id}", tx.getId()).session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"categoryId\":\"%s\"}".formatted(transport.getId())))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.categoryName").value("Transport"));
            mockMvc.perform(patch("/api/transactions/{id}", tx.getId()).session(session)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"categoryId\":null}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.categoryId").doesNotExist());
            assertThat(accountRepository.findById(tx.getAccount().getId()).orElseThrow().getBalance()).isEqualByComparingTo("2540.00");
        }
    }

    @Test
    void mapsCsvCategoriesOnlyToCompatibleDefaultsAndProtectsImportedFields() throws Exception {
        MockHttpSession session = register("csvcategories@example.com");
        User user = userRepository.findByEmailIgnoreCase("csvcategories@example.com").orElseThrow();
        Category ownCategory = categoryRepository.saveAndFlush(new Category(user, "Pet Care", CategoryType.expense));
        MockHttpSession other = register("csvprivate@example.com");
        User otherUser = userRepository.findByEmailIgnoreCase("csvprivate@example.com").orElseThrow();
        Category privateCategory = categoryRepository.saveAndFlush(new Category(otherUser, "Private", CategoryType.expense));

        mockMvc.perform(multipart("/api/transactions/import")
                        .file(csv("categories.csv", """
                                Date,Amount,Description,Category,Balance
                                2026-09-06,-5,Coffee,Cafes and restaurants,100
                                2026-09-05,-10,Vet,Pet Care,90
                                2026-09-04,-2,Treat,pet care,88
                                2026-09-03,-3,Private expense,Private,85
                                2026-09-02,-1,Reversal,Refunds,84
                                2026-09-01,20,Interest,Interest,104
                                2026-08-31,-4,Uncategorised,,100
                                """))
                        .session(session).param("accountName", "CSV"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.importedCount").value(7));

        var imported = transactionRepository
                .findAllByAccountUserIdOrderByTransactionDateDescCreatedAtDesc(user.getId())
                .stream()
                .map(transaction -> transactionRepository
                        .findByIdAndAccountUserId(transaction.getId(), user.getId())
                        .orElseThrow())
                .toList();
        FinancialTransaction coffee = imported.stream()
                .filter(transaction -> transaction.getDescription().equals("Coffee"))
                .findFirst()
                .orElseThrow();
        FinancialTransaction vet = imported.stream()
                .filter(transaction -> transaction.getDescription().equals("Vet"))
                .findFirst()
                .orElseThrow();
        FinancialTransaction treat = imported.stream()
                .filter(transaction -> transaction.getDescription().equals("Treat"))
                .findFirst()
                .orElseThrow();
        FinancialTransaction privateExpense = imported.stream()
                .filter(transaction -> transaction.getDescription().equals("Private expense"))
                .findFirst()
                .orElseThrow();
        FinancialTransaction reversal = imported.stream()
                .filter(transaction -> transaction.getDescription().equals("Reversal"))
                .findFirst()
                .orElseThrow();
        FinancialTransaction interest = imported.stream()
                .filter(transaction -> transaction.getDescription().equals("Interest"))
                .findFirst()
                .orElseThrow();
        FinancialTransaction uncategorised = imported.stream()
                .filter(transaction -> transaction.getDescription().equals("Uncategorised"))
                .findFirst()
                .orElseThrow();

        assertThat(coffee.getCategory().getName()).isEqualTo("Food");
        assertThat(coffee.getCategory().isDefaultCategory()).isTrue();
        assertThat(vet.getCategory()).isNull();
        assertThat(treat.getCategory()).isNull();
        assertThat(privateExpense.getCategory()).isNull();
        assertThat(reversal.getCategory()).isNull();
        assertThat(interest.getCategory()).isNull();
        assertThat(uncategorised.getCategory()).isNull();
        assertThat(categoryRepository.findByDefaultCategoryFalse())
                .extracting(Category::getId)
                .containsExactlyInAnyOrder(ownCategory.getId(), privateCategory.getId());

        FinancialTransaction tx = coffee;
        mockMvc.perform(patch("/api/transactions/{id}", tx.getId()).session(session)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":-20,\"categoryId\":null}"))
                .andExpect(status().isConflict());
        for (Category category : java.util.List.of(privateCategory,
                categoryRepository.findByDefaultCategoryTrueAndNameAndParentCategoryIsNull("Refunds").orElseThrow())) {
            mockMvc.perform(patch("/api/transactions/{id}", tx.getId()).session(session)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"categoryId\":\"%s\"}".formatted(category.getId())))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(patch("/api/transactions/{id}", tx.getId()).session(other)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"categoryId\":null}"))
                .andExpect(status().isNotFound());
        assertThat(accountRepository.findById(tx.getAccount().getId()).orElseThrow().getBalance()).isEqualByComparingTo("100.00");
    }

    private void createManual(MockHttpSession session, String description) throws Exception {
        createManual(session, description, "-8.50", "Manual");
    }

    private void createManual(
            MockHttpSession session,
            String description,
            String amount,
            String accountName
    ) throws Exception {
        mockMvc.perform(post("/api/transactions")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": %s,
                                  "description": "%s",
                                  "transactionDate": "2026-08-24",
                                  "accountName": "%s"
                                }
                                """.formatted(amount, description, accountName)))
                .andExpect(status().isCreated());
    }

    private MockMultipartFile csv(String filename, String content) {
        return new MockMultipartFile(
                "file", filename, "text/csv", content.getBytes(StandardCharsets.UTF_8)
        );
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

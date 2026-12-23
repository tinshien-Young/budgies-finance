package com.budgies.finance.config;

import com.budgies.finance.auth.dto.RegisterRequest;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.auth.repository.UserRepository;
import com.budgies.finance.auth.service.AuthService;
import com.budgies.finance.category.model.Category;
import com.budgies.finance.category.repository.CategoryRepository;
import com.budgies.finance.category.service.CategoryService;
import com.budgies.finance.transaction.dto.CreateTransactionRequest;
import com.budgies.finance.transaction.service.TransactionService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Seeds one demo user with a populated account so local/dev environments have
 * realistic data to look at without manual setup. Only runs under the "dev" profile.
 */
@Component
@Profile("dev")
public class DevDataSeeder implements ApplicationRunner {

    private static final String DEMO_EMAIL = "demo@example.com";
    private static final String DEMO_PASSWORD = "Password123!";
    private static final String DEMO_ACCOUNT_NAME = "Everyday Checking";

    private final UserRepository userRepository;
    private final AuthService authService;
    private final CategoryService categoryService;
    private final CategoryRepository categoryRepository;
    private final TransactionService transactionService;

    public DevDataSeeder(
            UserRepository userRepository,
            AuthService authService,
            CategoryService categoryService,
            CategoryRepository categoryRepository,
            TransactionService transactionService
    ) {
        this.userRepository = userRepository;
        this.authService = authService;
        this.categoryService = categoryService;
        this.categoryRepository = categoryRepository;
        this.transactionService = transactionService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByEmailIgnoreCase(DEMO_EMAIL)) {
            return;
        }

        categoryService.ensureDefaultCategories();

        User demoUser = authService.register(new RegisterRequest("Demo User", DEMO_EMAIL, DEMO_PASSWORD));
        seedTransactions(demoUser.getId());
    }

    private void seedTransactions(UUID userId) {
        UUID income = defaultCategoryId("Income");
        UUID food = defaultCategoryId("Food");
        UUID transport = defaultCategoryId("Transport");
        UUID entertainment = defaultCategoryId("Entertainment");
        UUID shopping = defaultCategoryId("Shopping");
        UUID bills = defaultCategoryId("Bills");

        LocalDate today = LocalDate.now();

        createTransaction(userId, "4500.00", "Monthly salary", today.minusDays(28), income);
        createTransaction(userId, "4500.00", "Monthly salary", today.minusDays(58), income);

        createTransaction(userId, "-1800.00", "Rent payment", today.minusDays(27), bills);
        createTransaction(userId, "-120.50", "Electricity bill", today.minusDays(25), bills);
        createTransaction(userId, "-65.00", "Internet bill", today.minusDays(24), bills);

        createTransaction(userId, "-84.32", "Woolworths groceries", today.minusDays(21), food);
        createTransaction(userId, "-42.10", "Coles groceries", today.minusDays(14), food);
        createTransaction(userId, "-15.90", "Coffee and lunch", today.minusDays(9), food);
        createTransaction(userId, "-57.60", "Weekly groceries", today.minusDays(2), food);

        createTransaction(userId, "-45.00", "Petrol", today.minusDays(19), transport);
        createTransaction(userId, "-23.40", "Opal top-up", today.minusDays(11), transport);
        createTransaction(userId, "-18.00", "Uber ride", today.minusDays(4), transport);

        createTransaction(userId, "-32.00", "Cinema tickets", today.minusDays(16), entertainment);
        createTransaction(userId, "-14.99", "Streaming subscription", today.minusDays(6), entertainment);

        createTransaction(userId, "-129.95", "New shoes", today.minusDays(13), shopping);
        createTransaction(userId, "-39.99", "Birthday gift", today.minusDays(5), shopping);
    }

    private void createTransaction(UUID userId, String amount, String description, LocalDate date, UUID categoryId) {
        transactionService.createManual(userId, new CreateTransactionRequest(
                new BigDecimal(amount),
                description,
                date,
                categoryId,
                DEMO_ACCOUNT_NAME,
                null
        ));
    }

    private UUID defaultCategoryId(String name) {
        Category category = categoryRepository.findByDefaultCategoryTrueAndNameAndParentCategoryIsNull(name)
                .orElseThrow(() -> new IllegalStateException("Default category not seeded: " + name));
        return category.getId();
    }
}

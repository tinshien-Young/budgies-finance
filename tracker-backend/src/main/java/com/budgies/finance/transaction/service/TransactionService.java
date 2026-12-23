package com.budgies.finance.transaction.service;

import com.budgies.finance.account.model.Account;
import com.budgies.finance.account.model.AccountType;
import com.budgies.finance.account.service.AccountService;
import com.budgies.finance.alert.service.AlertService;
import com.budgies.finance.api.ApiException;
import com.budgies.finance.category.model.Category;
import com.budgies.finance.category.model.CategoryType;
import com.budgies.finance.category.repository.CategoryRepository;
import com.budgies.finance.category.service.CategoryMappingService;
import com.budgies.finance.transaction.dto.CreateTransactionRequest;
import com.budgies.finance.transaction.dto.ImportTransactionsResponse;
import com.budgies.finance.transaction.dto.TransactionOptionsResponse;
import com.budgies.finance.transaction.dto.TransactionResponse;
import com.budgies.finance.transaction.dto.UpdateTransactionRequest;
import com.budgies.finance.transaction.model.FinancialTransaction;
import com.budgies.finance.transaction.model.TransactionSource;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class TransactionService {

    private static final long MAX_FILE_SIZE = 5L * 1024L * 1024L;
    private static final int MAX_IMPORT_ROWS = 10_000;
    private static final DateTimeFormatter AU_DATE = DateTimeFormatter.ofPattern("d/M/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    private final AccountService accountService;
    private final CategoryRepository categoryRepository;
    private final CategoryMappingService categoryMappingService;
    private final FinancialTransactionRepository transactionRepository;
    private final AlertService alertService;

    public TransactionService(
            AccountService accountService,
            CategoryRepository categoryRepository,
            CategoryMappingService categoryMappingService,
            FinancialTransactionRepository transactionRepository,
            AlertService alertService
    ) {
        this.accountService = accountService;
        this.categoryRepository = categoryRepository;
        this.categoryMappingService = categoryMappingService;
        this.transactionRepository = transactionRepository;
        this.alertService = alertService;
    }

    public List<TransactionResponse> list(UUID userId) {
        return transactionRepository.findAllByAccountUserIdOrderByTransactionDateDescCreatedAtDesc(userId)
                .stream()
                .map(TransactionResponse::from)
                .toList();
    }

    public TransactionResponse get(UUID userId, UUID transactionId) {
        return TransactionResponse.from(getOwnedTransaction(userId, transactionId));
    }

    public TransactionOptionsResponse options(UUID userId) {
        List<TransactionOptionsResponse.AccountOption> accounts = accountService
                .getAccounts(userId)
                .stream()
                .map(TransactionOptionsResponse.AccountOption::from)
                .toList();
        List<TransactionOptionsResponse.CategoryOption> categories = categoryRepository
                .findAllAvailable(userId)
                .stream()
                .map(TransactionOptionsResponse.CategoryOption::from)
                .toList();
        return new TransactionOptionsResponse(accounts, categories);
    }

    @Transactional
    public TransactionResponse createManual(UUID userId, CreateTransactionRequest request) {
        BigDecimal amount = normalizeAmount(request.amount(), null);
        Account account = accountService.getOrCreateForTransaction(
                userId, request.accountName(), AccountType.MANUAL, request.currency()
        );
        Category category = resolveCategory(userId, request.categoryId(), amount);
        FinancialTransaction transaction = new FinancialTransaction(
                account,
                category,
                amount,
                request.description().trim(),
                request.transactionDate(),
                TransactionSource.MANUAL
        );
        account.adjustBalance(amount);
        transaction = transactionRepository.saveAndFlush(transaction);
        if (category != null) {
            alertService.evaluateCategory(userId, category.getId(), transaction.getTransactionDate());
        }
        return TransactionResponse.from(transaction);
    }

    @Transactional
    public TransactionResponse update(UUID userId, UUID transactionId, UpdateTransactionRequest request) {
        if (!request.hasChanges()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Provide an amount, description, transaction date, category, or account to update."
            );
        }

        FinancialTransaction transaction = getOwnedTransaction(userId, transactionId);
        if (transaction.getSource() != TransactionSource.MANUAL
                && (!request.isCategoryIdProvided()
                || request.getAmount() != null || request.getDescription() != null
                || request.getTransactionDate() != null || request.getAccountId() != null)) {
            ensureManualTransaction(transaction);
        }

        BigDecimal oldAmount = transaction.getAmount();
        BigDecimal amount = request.getAmount() == null
                ? oldAmount
                : normalizeAmount(request.getAmount(), null);
        String description = request.getDescription() == null
                ? transaction.getDescription()
                : normalizeDescription(request.getDescription());
        LocalDate transactionDate = request.getTransactionDate() == null
                ? transaction.getTransactionDate()
                : request.getTransactionDate();
        Account oldAccount = transaction.getAccount();
        Account account = request.getAccountId() == null
                ? oldAccount
                : accountService.getAccount(userId, request.getAccountId());
        Category category = request.isCategoryIdProvided()
                ? resolveCategory(userId, request.getCategoryId(), amount)
                : transaction.getCategory();
        ensureCategoryMatchesAmount(category, amount);

        if (oldAccount.getId().equals(account.getId())) {
            account.adjustBalance(amount.subtract(oldAmount));
        } else {
            oldAccount.adjustBalance(oldAmount.negate());
            account.adjustBalance(amount);
        }

        transaction.update(account, category, amount, description, transactionDate);
        transaction = transactionRepository.saveAndFlush(transaction);
        if (category != null) {
            alertService.evaluateCategory(userId, category.getId(), transactionDate);
        }
        return TransactionResponse.from(transaction);
    }

    @Transactional
    public void delete(UUID userId, UUID transactionId) {
        FinancialTransaction transaction = getOwnedTransaction(userId, transactionId);
        ensureManualTransaction(transaction);
        transaction.getAccount().adjustBalance(transaction.getAmount().negate());
        transactionRepository.delete(transaction);
        transactionRepository.flush();
    }

    @Transactional
    public ImportTransactionsResponse importCsv(
            UUID userId,
            MultipartFile file,
            String accountName,
            String currency
    ) {
        CategoryMappingService.MappingSession categoryMapping = categoryMappingService.begin();
        List<ImportedRow> rows = parseCsv(file, categoryMapping);
        Account account = accountService.getOrCreateForTransaction(
                userId, accountName, AccountType.CSV_IMPORT, currency
        );
        BigDecimal importedTotal = BigDecimal.ZERO.setScale(2);
        List<FinancialTransaction> transactions = new ArrayList<>(rows.size());

        for (ImportedRow row : rows) {
            transactions.add(new FinancialTransaction(
                    account, row.category(), row.amount(), row.description(), row.date(), TransactionSource.IMPORT
            ));
            importedTotal = importedTotal.add(row.amount());
        }

        BigDecimal statementBalance = rows.get(0).statementBalance();
        if (statementBalance == null) {
            account.adjustBalance(importedTotal);
        } else {
            account.setStatementBalance(statementBalance);
        }
        transactionRepository.saveAll(transactions);
        transactionRepository.flush();
        rows.stream().filter(row -> row.category() != null)
                .map(row -> new CategoryDate(row.category().getId(), row.date())).distinct()
                .forEach(key -> alertService.evaluateCategory(userId, key.categoryId(), key.date()));
        return new ImportTransactionsResponse(rows.size(), account.getId(), account.getName());
    }

    public byte[] exportCsv(UUID userId) {
        StringWriter output = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(output, CSVFormat.DEFAULT.builder()
                .setHeader("Date", "Amount", "Description", "Account", "Category", "Source")
                .get())) {
            for (FinancialTransaction transaction
                    : transactionRepository.findAllByAccountUserIdOrderByTransactionDateDescCreatedAtDesc(userId)) {
                printer.printRecord(
                        transaction.getTransactionDate(),
                        transaction.getAmount().toPlainString(),
                        transaction.getDescription(),
                        transaction.getAccount().getName(),
                        transaction.getCategory() == null ? "" : transaction.getCategory().getName(),
                        transaction.getSource().getDatabaseValue()
                );
            }
        } catch (IOException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not export transactions.", exception);
        }
        return ("\uFEFF" + output).getBytes(StandardCharsets.UTF_8);
    }

    private Category resolveCategory(UUID userId, UUID categoryId, BigDecimal amount) {
        if (categoryId == null) {
            return null;
        }
        Category category = categoryRepository.findAvailableById(categoryId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Category is not available."));
        ensureCategoryMatchesAmount(category, amount);
        return category;
    }

    private void ensureCategoryMatchesAmount(Category category, BigDecimal amount) {
        if (category == null) {
            return;
        }
        CategoryType expectedType = amount.signum() > 0 ? CategoryType.income : CategoryType.expense;
        if (expectedType != category.getType()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Category type does not match the transaction amount.");
        }
    }

    private FinancialTransaction getOwnedTransaction(UUID userId, UUID transactionId) {
        return transactionRepository.findByIdAndAccountUserId(transactionId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Transaction was not found."));
    }

    private void ensureManualTransaction(FinancialTransaction transaction) {
        if (transaction.getSource() != TransactionSource.MANUAL) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Only manual transactions can be changed or deleted individually."
            );
        }
    }

    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Description is required.");
        }
        return description.trim();
    }

    private List<ImportedRow> parseCsv(
            MultipartFile file,
            CategoryMappingService.MappingSession categoryMapping
    ) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose a CSV file to import.");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CSV file must be 5 MB or smaller.");
        }
        String filename = file.getOriginalFilename();
        if (filename != null && !filename.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only CSV files can be imported.");
        }

        List<ImportedRow> rows = new ArrayList<>();
        int balanceColumn = 3;
        int categoryColumn = 4;
        boolean headerSeen = false;
        try (InputStreamReader reader = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8);
             CSVParser parser = CSVFormat.DEFAULT.builder().setTrim(true).get().parse(reader)) {
            for (CSVRecord record : parser) {
                if (isBlank(record)) {
                    continue;
                }
                if (rows.isEmpty() && !headerSeen && isHeader(record)) {
                    headerSeen = true;
                    balanceColumn = -1;
                    categoryColumn = -1;
                    for (int i = 3; i < record.size(); i++) {
                        String column = record.get(i).trim().toLowerCase(Locale.ROOT).replace('_', ' ');
                        if (column.equals("balance") || column.equals("statement balance")) balanceColumn = i;
                        if (column.equals("category")) categoryColumn = i;
                    }
                    continue;
                }
                if (record.size() < 3) {
                    throw invalidRow(record, "expected date, amount and description");
                }
                if (rows.size() >= MAX_IMPORT_ROWS) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "CSV can contain at most 10,000 transactions.");
                }

                LocalDate date = parseDate(cleanBom(record.get(0)), record);
                BigDecimal amount = parseAmount(record.get(1), record);
                String description = record.get(2).trim();
                if (description.isBlank()) {
                    throw invalidRow(record, "description is required");
                }
                if (description.length() > 2000) {
                    throw invalidRow(record, "description is too long");
                }
                BigDecimal statementBalance = balanceColumn >= 0 && record.size() > balanceColumn
                        ? parseOptionalBalance(record.get(balanceColumn))
                        : null;
                Category category = categoryColumn >= 0 && record.size() > categoryColumn
                        ? categoryMapping.resolveCsvCategory(record.get(categoryColumn), amount)
                        : null;
                rows.add(new ImportedRow(date, amount, description, statementBalance, category));
            }
        } catch (ApiException exception) {
            throw exception;
        } catch (IOException | IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CSV file could not be read.", exception);
        }

        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CSV file contains no transactions.");
        }
        return rows;
    }

    private LocalDate parseDate(String value, CSVRecord record) {
        for (DateTimeFormatter formatter : List.of(DateTimeFormatter.ISO_LOCAL_DATE, AU_DATE)) {
            try {
                return LocalDate.parse(value.trim(), formatter);
            } catch (DateTimeParseException ignored) {
                // Try the next supported date format.
            }
        }
        throw invalidRow(record, "date must use YYYY-MM-DD or DD/MM/YYYY");
    }

    private BigDecimal parseAmount(String value, CSVRecord record) {
        String normalized = value.trim();
        if (normalized.isBlank()) {
            throw invalidRow(record, "amount is required");
        }
        if (normalized.startsWith("(") && normalized.endsWith(")")) {
            normalized = "-" + normalized.substring(1, normalized.length() - 1);
        }
        normalized = normalized.replace("$", "").replace(",", "").replace(" ", "");
        try {
            return normalizeAmount(new BigDecimal(normalized), record);
        } catch (NumberFormatException exception) {
            throw invalidRow(record, "amount is not a valid number");
        }
    }

    private BigDecimal parseOptionalBalance(String value) {
        String normalized = value.trim();
        if (normalized.isBlank()) {
            return null;
        }
        if (normalized.startsWith("(") && normalized.endsWith(")")) {
            normalized = "-" + normalized.substring(1, normalized.length() - 1);
        }
        normalized = normalized.replace("$", "").replace(",", "").replace(" ", "");
        try {
            BigDecimal balance = new BigDecimal(normalized).setScale(2, RoundingMode.HALF_UP);
            return balance.precision() <= 14 ? balance : null;
        } catch (NumberFormatException exception) {
            // Other CSV formats may use the fourth column for account or category data.
            return null;
        }
    }

    private BigDecimal normalizeAmount(BigDecimal amount, CSVRecord record) {
        if (amount == null || amount.signum() == 0) {
            if (record == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Amount must not be zero.");
            }
            throw invalidRow(record, "amount must not be zero");
        }
        BigDecimal rounded = amount.setScale(2, RoundingMode.HALF_UP);
        if (rounded.precision() > 14) {
            if (record == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Amount is too large.");
            }
            throw invalidRow(record, "amount is too large");
        }
        return rounded;
    }

    private boolean isHeader(CSVRecord record) {
        if (record.size() < 3) {
            return false;
        }
        String date = cleanBom(record.get(0)).trim().toLowerCase(Locale.ROOT).replace("_", " ");
        String amount = record.get(1).trim().toLowerCase(Locale.ROOT);
        String description = record.get(2).trim().toLowerCase(Locale.ROOT);
        return (date.equals("date") || date.equals("transaction date"))
                && amount.equals("amount")
                && (description.equals("description") || description.equals("details"));
    }

    private boolean isBlank(CSVRecord record) {
        for (String value : record) {
            if (!value.isBlank()) {
                return false;
            }
        }
        return true;
    }

    private String cleanBom(String value) {
        return value.startsWith("\uFEFF") ? value.substring(1) : value;
    }

    private ApiException invalidRow(CSVRecord record, String reason) {
        return new ApiException(HttpStatus.BAD_REQUEST, "CSV row " + record.getRecordNumber() + ": " + reason + ".");
    }

    private record ImportedRow(
            LocalDate date,
            BigDecimal amount,
            String description,
            BigDecimal statementBalance,
            Category category
    ) {
    }

    private record CategoryDate(UUID categoryId, LocalDate date) {}
}

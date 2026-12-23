package com.budgies.finance.category.service;

import com.budgies.finance.category.model.Category;
import com.budgies.finance.category.model.CategoryType;
import com.budgies.finance.category.repository.CategoryRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class CategoryMappingService {

    private final CategoryRepository categoryRepository;

    public CategoryMappingService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public MappingSession begin() {
        return new MappingSession(categoryRepository.findByDefaultCategoryTrueOrderByNameAsc());
    }

    public final class MappingSession {

        private final Map<CategoryKey, Category> categoriesByKey = new HashMap<>();

        private MappingSession(List<Category> defaultCategories) {
            defaultCategories.forEach(category -> categoriesByKey.put(
                    new CategoryKey(category.getType(), keyName(category.getName())),
                    category
            ));
        }

        public Category resolveProviderCategory(
                BigDecimal amount,
                String transactionClass,
                String categoryName,
                String categoryGroup
        ) {
            CategoryType type = categoryType(amount);
            String mappedDefaultName = mappedDefaultName(transactionClass, categoryName, categoryGroup, type);
            return firstDefaultCategory(
                    type,
                    mappedDefaultName,
                    categoryName,
                    categoryGroup,
                    humanize(transactionClass)
            );
        }

        public Category resolveCsvCategory(String categoryName, BigDecimal amount) {
            if (categoryName == null || categoryName.isBlank()) {
                return null;
            }

            CategoryType type = categoryType(amount);
            String normalizedName = normalizeName(categoryName);
            Category exactMatch = defaultCategory(type, normalizedName);
            if (exactMatch != null) {
                return exactMatch;
            }

            String mappedDefaultName = mappedDefaultName(null, normalizedName, null, type);
            return defaultCategory(type, mappedDefaultName);
        }

        private Category firstDefaultCategory(CategoryType type, String... names) {
            for (String name : names) {
                Category category = defaultCategory(type, name);
                if (category != null) {
                    return category;
                }
            }
            return null;
        }

        private Category defaultCategory(CategoryType type, String name) {
            if (name == null || name.isBlank()) {
                return null;
            }
            return categoriesByKey.get(new CategoryKey(type, keyName(normalizeName(name))));
        }
    }

    private String mappedDefaultName(
            String transactionClass,
            String categoryName,
            String categoryGroup,
            CategoryType type
    ) {
        String normalizedClass = keyName(transactionClass);
        if (type == CategoryType.income) {
            if ("transfer".equals(normalizedClass)) {
                return "Transfers In";
            }
            if ("refund".equals(normalizedClass)) {
                return "Refunds";
            }
            if ("direct-credit".equals(normalizedClass)) {
                return "Income";
            }
            return null;
        }

        if ("transfer".equals(normalizedClass)) {
            return "Transfers Out";
        }
        if ("bank-fee".equals(normalizedClass) || "loan-interest".equals(normalizedClass)) {
            return "Bills";
        }

        String taxonomy = String.join(" ",
                nullToEmpty(categoryGroup),
                nullToEmpty(categoryName),
                nullToEmpty(transactionClass)
        ).toLowerCase(Locale.ROOT);
        if (containsAny(taxonomy, "rent", "rental", "real estate")) {
            return "Rent";
        }
        if (containsAny(taxonomy, "electricity", "electric power", "energy supply")) {
            return "Electricity";
        }
        if (containsAny(taxonomy, "internet", "telecommunication", "wifi")) {
            return "Wifi";
        }
        if (containsAny(taxonomy, "subscription")) {
            return "Subscriptions";
        }
        if (containsAny(taxonomy, "food", "beverage", "restaurant", "cafe", "coffee", "grocery")) {
            return "Food";
        }
        if (containsAny(taxonomy, "entertainment", "arts", "recreation", "cinema")) {
            return "Entertainment";
        }
        if (containsAny(taxonomy, "transport", "postal", "travel", "taxi", "transit")) {
            return "Transport";
        }
        if (containsAny(taxonomy, "education", "training", "school", "university")) {
            return "Education";
        }
        if (containsAny(taxonomy, "retail", "shopping")) {
            return "Shopping";
        }
        return null;
    }

    private boolean containsAny(String value, String... candidates) {
        String normalizedValue = value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
        List<String> words = normalizedValue.isEmpty()
                ? List.of()
                : List.of(normalizedValue.split("\\s+"));
        for (String candidate : candidates) {
            String normalizedCandidate = candidate.toLowerCase(Locale.ROOT)
                    .replaceAll("[^a-z0-9]+", " ")
                    .trim();
            if (normalizedCandidate.contains(" ")
                    && (" " + normalizedValue + " ").contains(" " + normalizedCandidate + " ")) {
                return true;
            }
            if (!normalizedCandidate.contains(" ")
                    && words.stream().anyMatch(word -> word.startsWith(normalizedCandidate))) {
                return true;
            }
        }
        return false;
    }

    private CategoryType categoryType(BigDecimal amount) {
        return amount.signum() > 0 ? CategoryType.income : CategoryType.expense;
    }

    private String normalizeName(String value) {
        return value.replaceAll("\\p{Cntrl}", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String humanize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String[] words = value.trim().toLowerCase(Locale.ROOT).split("[-_\\s]+");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) {
                continue;
            }
            if (!result.isEmpty()) {
                result.append(' ');
            }
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private String keyName(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private record CategoryKey(CategoryType type, String normalizedName) {
    }
}

package com.budgies.finance.assistant;

import com.budgies.finance.api.ApiException;
import com.budgies.finance.budget.model.Budget;
import com.budgies.finance.budget.repository.BudgetCategoryRepository;
import com.budgies.finance.budget.repository.BudgetRepository;
import com.budgies.finance.goal.model.Goal;
import com.budgies.finance.goal.repository.GoalRepository;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class AssistantFactsService {
    private final GoalRepository goals;
    private final BudgetRepository budgets;
    private final BudgetCategoryRepository limits;
    private final FinancialTransactionRepository transactions;

    public AssistantFactsService(GoalRepository goals, BudgetRepository budgets,
                                 BudgetCategoryRepository limits, FinancialTransactionRepository transactions) {
        this.goals = goals;
        this.budgets = budgets;
        this.limits = limits;
        this.transactions = transactions;
    }

    @Transactional(readOnly = true)
    public AssistantFacts build(UUID userId, AssistantRequest request) {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(89);
        var selectedGoal = request.goalId() == null ? null : goals.findByIdAndUser_Id(request.goalId(), userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Goal was not found."));
        var selectedBudget = request.budgetId() == null ? null : budgets.findByIdAndUser_Id(request.budgetId(), userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Budget was not found."));

        var goalList = new ArrayList<Goal>();
        if (selectedGoal != null) goalList.add(selectedGoal);
        var allGoals = goals.findAllByUser_IdOrderByTargetDateAsc(userId);
        for (var goal : allGoals) {
            if (goalList.size() >= 12) break;
            if (selectedGoal == null || !selectedGoal.getId().equals(goal.getId())) goalList.add(goal);
        }
        var goalSnapshots = goalList.stream().map(goal -> {
            BigDecimal remaining = goal.getTargetAmount().subtract(goal.getCurrentAmount()).max(BigDecimal.ZERO);
            long days = goal.getTargetDate() == null ? 0 : ChronoUnit.DAYS.between(today, goal.getTargetDate());
            BigDecimal daily = days > 0 ? remaining.divide(BigDecimal.valueOf(days), 2, RoundingMode.UP) : null;
            BigDecimal weekly = days > 0 ? remaining.multiply(BigDecimal.valueOf(7))
                    .divide(BigDecimal.valueOf(days), 2, RoundingMode.UP) : null;
            return new AssistantFacts.GoalSnapshot(goal.getName(), goal.getTargetAmount(), goal.getCurrentAmount(),
                    remaining, goal.getTargetDate(), days, daily, weekly, goal.getStatus().name());
        }).toList();

        var budgetList = new ArrayList<Budget>();
        if (selectedBudget != null) budgetList.add(selectedBudget);
        for (var budget : budgets.findAllByUser_IdOrderByStartDateDesc(userId)) {
            if (budgetList.size() >= 4) break;
            if (selectedBudget == null || !selectedBudget.getId().equals(budget.getId())) budgetList.add(budget);
        }
        var budgetSnapshots = new ArrayList<AssistantFacts.BudgetSnapshot>();
        for (var budget : budgetList) {
            var limitSnapshots = limits.findAllByBudget_IdOrderByCategory_NameAsc(budget.getId()).stream().limit(20)
                    .map(limit -> new AssistantFacts.LimitSnapshot(limit.getCategory().getName(), limit.getLimitAmount(),
                            transactions.sumExpenseForCategoryPeriodAndCurrency(userId, request.currency(), limit.getCategory().getId(),
                                    budget.getStartDate(), budget.getEndDate() == null ? today : budget.getEndDate())))
                    .toList();
            budgetSnapshots.add(new AssistantFacts.BudgetSnapshot(budget.getName(), budget.getPeriod().name(),
                    budget.getStartDate(), budget.getEndDate(), budget.getTotalAmount(), limitSnapshots));
        }

        var totals = transactions.summarizeForGoalPlan(userId, request.currency(), start, today);
        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expenses = BigDecimal.ZERO;
        long count = 0;
        var categories = new ArrayList<AssistantFacts.CategorySpending>();
        for (var row : totals) {
            income = income.add(row.getIncome());
            expenses = expenses.add(row.getExpenses());
            count += row.getTransactionCount();
            if (row.getExpenses().signum() > 0) {
                BigDecimal avg = monthly(row.getExpenses());
                // A reference from past spending, never an automatically applied budget limit.
                BigDecimal reference = avg.multiply(new BigDecimal("1.10"))
                        .divide(BigDecimal.TEN, 0, RoundingMode.CEILING).multiply(BigDecimal.TEN);
                categories.add(new AssistantFacts.CategorySpending(
                        row.getCategoryName() == null ? "Uncategorized" : row.getCategoryName(), avg, reference));
            }
        }
        categories.sort(Comparator.comparing(AssistantFacts.CategorySpending::averageMonthlyExpense).reversed());
        if (categories.size() > 20) {
            BigDecimal other = categories.subList(20, categories.size()).stream()
                    .map(AssistantFacts.CategorySpending::averageMonthlyExpense)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            categories = new ArrayList<>(categories.subList(0, 20));
            categories.add(new AssistantFacts.CategorySpending("Other categories", other, null));
        }
        var limitations = new ArrayList<>(List.of(
                "Goals have no saved currency; the selected currency is an assumption and no conversion is performed.",
                "Budget totals and limits have no saved currency; verify their currency before comparing to account spending.",
                "Monthly averages are 90-day totals divided by three, not a forecast or disposable income.",
                "Reference limits are past monthly averages plus 10%, rounded up to the next 10; they are examples, not affordability recommendations.",
                "Historical records may be incomplete or include transfers. Essential costs, debts and future bills are not identified reliably.",
                "Only up to 12 goals, 4 budgets, 20 limits per budget and 20 spending categories are included."));
        if (count == 0) limitations.add("No transactions were recorded in this currency in the last 90 days.");
        return new AssistantFacts(request.currency(), today, start, count, monthly(income), monthly(expenses),
                List.copyOf(categories), allGoals.size(), goalSnapshots, List.copyOf(budgetSnapshots), List.copyOf(limitations));
    }

    private BigDecimal monthly(BigDecimal value) {
        return value.divide(BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);
    }
}

package com.budgies.finance.alert.service;

import com.budgies.finance.alert.dto.AlertResponse;
import com.budgies.finance.alert.model.Alert;
import com.budgies.finance.alert.model.AlertType;
import com.budgies.finance.alert.repository.AlertRepository;
import com.budgies.finance.api.ApiException;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.budget.model.BudgetCategory;
import com.budgies.finance.budget.repository.BudgetCategoryRepository;
import com.budgies.finance.goal.model.Goal;
import com.budgies.finance.transaction.repository.FinancialTransactionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class AlertService {

    private final AlertRepository alertRepository;
    private final BudgetCategoryRepository budgetCategoryRepository;
    private final FinancialTransactionRepository transactionRepository;

    public AlertService(
            AlertRepository alertRepository,
            BudgetCategoryRepository budgetCategoryRepository,
            FinancialTransactionRepository transactionRepository
    ) {
        this.alertRepository = alertRepository;
        this.budgetCategoryRepository = budgetCategoryRepository;
        this.transactionRepository = transactionRepository;
    }

    public List<AlertResponse> list(UUID userId, boolean unreadOnly) {
        List<Alert> alerts = unreadOnly
                ? alertRepository.findAllByUser_IdAndReadFalseOrderByTriggeredAtDesc(userId)
                : alertRepository.findAllByUser_IdOrderByTriggeredAtDesc(userId);
        return alerts.stream().map(AlertResponse::from).toList();
    }

    @Transactional
    public AlertResponse markRead(UUID userId, UUID alertId) {
        Alert alert = alertRepository.findByIdAndUser_Id(alertId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Alert was not found."));
        alert.markRead();
        return AlertResponse.from(alertRepository.saveAndFlush(alert));
    }

    @Transactional
    public void evaluateCategory(UUID userId, UUID categoryId, LocalDate transactionDate) {
        budgetCategoryRepository.findAllByBudget_User_IdAndCategory_Id(userId, categoryId).stream()
                .filter(limit -> !transactionDate.isBefore(limit.getBudget().getStartDate()))
                .filter(limit -> !transactionDate.isAfter(limit.getBudget().getEndDate()))
                .forEach(this::evaluateBudgetLimit);
    }

    @Transactional
    public void evaluateBudgetLimit(BudgetCategory limit) {
        BigDecimal actualSpend = transactionRepository.sumExpenseForCategoryAndPeriod(
                limit.getBudget().getUser().getId(),
                limit.getCategory().getId(),
                limit.getBudget().getStartDate(),
                limit.getBudget().getEndDate()
        );
        if (actualSpend.compareTo(limit.getLimitAmount()) <= 0) {
            return;
        }

        User user = limit.getBudget().getUser();
        if (alertRepository.existsByUser_IdAndBudget_IdAndCategory_IdAndType(
                user.getId(), limit.getBudget().getId(), limit.getCategory().getId(), AlertType.overlimit
        )) {
            return;
        }

        String message = "Budget '" + limit.getBudget().getName() + "' exceeded for category '"
                + limit.getCategory().getName() + "'.";
        alertRepository.save(new Alert(user, limit.getBudget(), limit.getCategory(), AlertType.overlimit, message));
    }

    @Transactional
    public void createGoalCompletedAlert(Goal goal) {
        String message = "Savings goal '" + goal.getName() + "' completed.";
        alertRepository.save(new Alert(goal.getUser(), goal, AlertType.goal_completed, message));
    }
}

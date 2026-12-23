package com.budgies.finance.budget.repository;

import com.budgies.finance.budget.model.Budget;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BudgetRepository extends JpaRepository<Budget, UUID> {
    List<Budget> findAllByUser_IdOrderByStartDateDesc(UUID userId);
    Optional<Budget> findByIdAndUser_Id(UUID budgetId, UUID userId);
}

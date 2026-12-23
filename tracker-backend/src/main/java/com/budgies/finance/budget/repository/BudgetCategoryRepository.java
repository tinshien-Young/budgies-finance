package com.budgies.finance.budget.repository;

import com.budgies.finance.budget.model.BudgetCategory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BudgetCategoryRepository extends JpaRepository<BudgetCategory, UUID> {

    @EntityGraph(attributePaths = {"budget", "category"})
    List<BudgetCategory> findAllByBudget_User_IdAndCategory_Id(UUID userId, UUID categoryId);

    @EntityGraph(attributePaths = "category")
    List<BudgetCategory> findAllByBudget_IdOrderByCategory_NameAsc(UUID budgetId);

    Optional<BudgetCategory> findByBudget_IdAndCategory_Id(UUID budgetId, UUID categoryId);
}

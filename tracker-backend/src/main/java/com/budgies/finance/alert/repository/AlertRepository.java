package com.budgies.finance.alert.repository;

import com.budgies.finance.alert.model.Alert;
import com.budgies.finance.alert.model.AlertType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AlertRepository extends JpaRepository<Alert, UUID> {

    @EntityGraph(attributePaths = "budget")
    List<Alert> findAllByUser_IdOrderByTriggeredAtDesc(UUID userId);

    @EntityGraph(attributePaths = "budget")
    List<Alert> findAllByUser_IdAndReadFalseOrderByTriggeredAtDesc(UUID userId);

    @EntityGraph(attributePaths = "budget")
    Optional<Alert> findByIdAndUser_Id(UUID alertId, UUID userId);

    boolean existsByUser_IdAndBudget_IdAndCategory_IdAndType(
            UUID userId, UUID budgetId, UUID categoryId, AlertType type
    );
}

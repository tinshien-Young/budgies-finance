package com.budgies.finance.goal.repository;

import com.budgies.finance.goal.model.Goal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GoalRepository extends JpaRepository<Goal, UUID> {
    List<Goal> findAllByUser_IdOrderByTargetDateAsc(UUID userId);
    Optional<Goal> findByIdAndUser_Id(UUID goalId, UUID userId);
}

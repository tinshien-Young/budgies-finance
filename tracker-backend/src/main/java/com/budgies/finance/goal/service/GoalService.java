package com.budgies.finance.goal.service;

import com.budgies.finance.alert.service.AlertService;
import com.budgies.finance.api.ApiException;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.auth.repository.UserRepository;
import com.budgies.finance.goal.dto.CreateGoalRequest;
import com.budgies.finance.goal.dto.GoalContributionRequest;
import com.budgies.finance.goal.dto.GoalResponse;
import com.budgies.finance.goal.model.Goal;
import com.budgies.finance.goal.repository.GoalRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class GoalService {

    private final GoalRepository goalRepository;
    private final UserRepository userRepository;
    private final AlertService alertService;

    public GoalService(GoalRepository goalRepository, UserRepository userRepository, AlertService alertService) {
        this.goalRepository = goalRepository;
        this.userRepository = userRepository;
        this.alertService = alertService;
    }

    public List<GoalResponse> list(UUID userId) {
        return goalRepository.findAllByUser_IdOrderByTargetDateAsc(userId).stream()
                .map(GoalResponse::from)
                .toList();
    }

    public GoalResponse get(UUID userId, UUID goalId) {
        return GoalResponse.from(getOwnedGoal(userId, goalId));
    }

    @Transactional
    public GoalResponse create(UUID userId, CreateGoalRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required."));
        Goal goal = new Goal(
                user,
                request.name().trim(),
                request.targetAmount().setScale(2, RoundingMode.HALF_UP),
                request.targetDate()
        );
        return GoalResponse.from(goalRepository.saveAndFlush(goal));
    }

    @Transactional
    public GoalResponse contribute(UUID userId, UUID goalId, GoalContributionRequest request) {
        Goal goal = getOwnedGoal(userId, goalId);
        BigDecimal amount = request.amount().setScale(2, RoundingMode.HALF_UP);
        if (goal.getCurrentAmount().add(amount).precision() > 14) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Contribution would make the goal amount too large.");
        }
        boolean completed = goal.contribute(amount);
        goal = goalRepository.saveAndFlush(goal);
        if (completed) {
            alertService.createGoalCompletedAlert(goal);
        }
        return GoalResponse.from(goal);
    }

    private Goal getOwnedGoal(UUID userId, UUID goalId) {
        return goalRepository.findByIdAndUser_Id(goalId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Goal was not found."));
    }
}

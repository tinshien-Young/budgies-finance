package com.budgies.finance.goal.controller;

import com.budgies.finance.auth.service.SessionAuthentication;
import com.budgies.finance.goal.dto.CreateGoalRequest;
import com.budgies.finance.goal.dto.GoalContributionRequest;
import com.budgies.finance.goal.dto.GoalResponse;
import com.budgies.finance.goal.service.GoalService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/goals")
public class GoalController {

    private final GoalService goalService;
    private final SessionAuthentication sessionAuthentication;

    public GoalController(GoalService goalService, SessionAuthentication sessionAuthentication) {
        this.goalService = goalService;
        this.sessionAuthentication = sessionAuthentication;
    }

    @GetMapping
    public List<GoalResponse> list(HttpServletRequest request) {
        return goalService.list(userId(request));
    }

    @GetMapping("/{goalId}")
    public GoalResponse get(@PathVariable UUID goalId, HttpServletRequest request) {
        return goalService.get(userId(request), goalId);
    }

    @PostMapping
    public ResponseEntity<GoalResponse> create(
            @Valid @RequestBody CreateGoalRequest body,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(goalService.create(userId(request), body));
    }

    @PostMapping("/{goalId}/contributions")
    public GoalResponse contribute(
            @PathVariable UUID goalId,
            @Valid @RequestBody GoalContributionRequest body,
            HttpServletRequest request
    ) {
        return goalService.contribute(userId(request), goalId, body);
    }

    private UUID userId(HttpServletRequest request) {
        return sessionAuthentication.requireUserId(request);
    }
}

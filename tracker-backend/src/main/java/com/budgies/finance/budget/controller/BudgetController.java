package com.budgies.finance.budget.controller;

import com.budgies.finance.auth.service.SessionAuthentication;
import com.budgies.finance.budget.dto.BudgetLimitResponse;
import com.budgies.finance.budget.dto.BudgetResponse;
import com.budgies.finance.budget.dto.CreateBudgetRequest;
import com.budgies.finance.budget.dto.SetBudgetLimitRequest;
import com.budgies.finance.budget.dto.UpdateBudgetRequest;
import com.budgies.finance.budget.service.BudgetService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/budgets")
public class BudgetController {

    private final BudgetService budgetService;
    private final SessionAuthentication sessionAuthentication;

    public BudgetController(BudgetService budgetService, SessionAuthentication sessionAuthentication) {
        this.budgetService = budgetService;
        this.sessionAuthentication = sessionAuthentication;
    }

    @GetMapping
    public List<BudgetResponse> list(HttpServletRequest request) {
        return budgetService.list(userId(request));
    }

    @GetMapping("/{budgetId}")
    public BudgetResponse get(@PathVariable UUID budgetId, HttpServletRequest request) {
        return budgetService.get(userId(request), budgetId);
    }

    @PostMapping
    public ResponseEntity<BudgetResponse> create(
            @Valid @RequestBody CreateBudgetRequest body,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(budgetService.create(userId(request), body));
    }

    @PatchMapping("/{budgetId}")
    public BudgetResponse update(
            @PathVariable UUID budgetId,
            @Valid @RequestBody UpdateBudgetRequest body,
            HttpServletRequest request
    ) {
        return budgetService.updateTotalAmount(userId(request), budgetId, body);
    }

    @PutMapping("/{budgetId}/categories/{categoryId}")
    public BudgetLimitResponse setLimit(
            @PathVariable UUID budgetId,
            @PathVariable UUID categoryId,
            @Valid @RequestBody SetBudgetLimitRequest body,
            HttpServletRequest request
    ) {
        return budgetService.setLimit(userId(request), budgetId, categoryId, body);
    }

    private UUID userId(HttpServletRequest request) {
        return sessionAuthentication.requireUserId(request);
    }
}

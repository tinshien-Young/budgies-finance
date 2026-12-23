package com.budgies.finance.account.controller;

import com.budgies.finance.account.dto.AccountResponse;
import com.budgies.finance.account.dto.CreateAccountRequest;
import com.budgies.finance.account.dto.UpdateAccountRequest;
import com.budgies.finance.account.service.AccountService;
import com.budgies.finance.auth.service.SessionAuthentication;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;
    private final SessionAuthentication sessionAuthentication;

    public AccountController(AccountService accountService, SessionAuthentication sessionAuthentication) {
        this.accountService = accountService;
        this.sessionAuthentication = sessionAuthentication;
    }

    @GetMapping
    public List<AccountResponse> getAccounts(HttpServletRequest servletRequest) {
        UUID userId = sessionAuthentication.requireUserId(servletRequest);
        return accountService.getAccounts(userId).stream()
                .map(AccountResponse::from)
                .toList();
    }

    @GetMapping("/{accountId}")
    public AccountResponse getAccount(
            @PathVariable UUID accountId,
            HttpServletRequest servletRequest
    ) {
        UUID userId = sessionAuthentication.requireUserId(servletRequest);
        return AccountResponse.from(accountService.getAccount(userId, accountId));
    }

    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(
            @Valid @RequestBody CreateAccountRequest request,
            HttpServletRequest servletRequest
    ) {
        UUID userId = sessionAuthentication.requireUserId(servletRequest);
        AccountResponse response = AccountResponse.from(accountService.createAccount(userId, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/{accountId}")
    public AccountResponse updateAccount(
            @PathVariable UUID accountId,
            @Valid @RequestBody UpdateAccountRequest request,
            HttpServletRequest servletRequest
    ) {
        UUID userId = sessionAuthentication.requireUserId(servletRequest);
        return AccountResponse.from(accountService.updateAccount(userId, accountId, request));
    }

    @DeleteMapping("/{accountId}")
    public ResponseEntity<Void> deleteAccount(
            @PathVariable UUID accountId,
            HttpServletRequest servletRequest
    ) {
        UUID userId = sessionAuthentication.requireUserId(servletRequest);
        accountService.deleteAccount(userId, accountId);
        return ResponseEntity.noContent().build();
    }
}

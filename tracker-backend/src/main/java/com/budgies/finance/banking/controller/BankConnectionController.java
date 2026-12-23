package com.budgies.finance.banking.controller;

import com.budgies.finance.auth.service.SessionAuthentication;
import com.budgies.finance.banking.dto.BankAuthLinkResponse;
import com.budgies.finance.banking.dto.BankConnectionResponse;
import com.budgies.finance.banking.dto.BankSyncResponse;
import com.budgies.finance.banking.dto.CreateBankLinkRequest;
import com.budgies.finance.banking.service.BankConnectionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/bank-connections")
public class BankConnectionController {

    private final BankConnectionService connectionService;
    private final SessionAuthentication sessionAuthentication;

    public BankConnectionController(
            BankConnectionService connectionService,
            SessionAuthentication sessionAuthentication
    ) {
        this.connectionService = connectionService;
        this.sessionAuthentication = sessionAuthentication;
    }

    @GetMapping
    public List<BankConnectionResponse> list(HttpServletRequest servletRequest) {
        return connectionService.list(currentUserId(servletRequest));
    }

    @PostMapping("/link")
    public ResponseEntity<BankAuthLinkResponse> createLink(
            @Valid @RequestBody CreateBankLinkRequest request,
            HttpServletRequest servletRequest
    ) {
        BankAuthLinkResponse response = connectionService.createLink(
                currentUserId(servletRequest),
                request.mobile()
        );
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }

    @PostMapping("/{connectionId}/sync")
    public BankSyncResponse sync(
            @PathVariable UUID connectionId,
            HttpServletRequest servletRequest
    ) {
        return connectionService.sync(currentUserId(servletRequest), connectionId);
    }

    @DeleteMapping("/{connectionId}")
    public ResponseEntity<Void> disconnect(
            @PathVariable UUID connectionId,
            HttpServletRequest servletRequest
    ) {
        connectionService.disconnect(currentUserId(servletRequest), connectionId);
        return ResponseEntity.noContent().build();
    }

    private UUID currentUserId(HttpServletRequest request) {
        return sessionAuthentication.requireUserId(request);
    }
}

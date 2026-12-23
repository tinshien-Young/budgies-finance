package com.budgies.finance.alert.controller;

import com.budgies.finance.alert.dto.AlertResponse;
import com.budgies.finance.alert.service.AlertService;
import com.budgies.finance.auth.service.SessionAuthentication;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertService alertService;
    private final SessionAuthentication sessionAuthentication;

    public AlertController(AlertService alertService, SessionAuthentication sessionAuthentication) {
        this.alertService = alertService;
        this.sessionAuthentication = sessionAuthentication;
    }

    @GetMapping
    public List<AlertResponse> list(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            HttpServletRequest request
    ) {
        return alertService.list(sessionAuthentication.requireUserId(request), unreadOnly);
    }

    @PatchMapping("/{alertId}/read")
    public AlertResponse markRead(@PathVariable UUID alertId, HttpServletRequest request) {
        return alertService.markRead(sessionAuthentication.requireUserId(request), alertId);
    }
}

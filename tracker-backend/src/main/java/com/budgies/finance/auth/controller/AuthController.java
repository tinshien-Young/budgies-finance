package com.budgies.finance.auth.controller;

import com.budgies.finance.auth.dto.AuthenticatedUserResponse;
import com.budgies.finance.auth.dto.ChangePasswordRequest;
import com.budgies.finance.auth.dto.DeleteAccountRequest;
import com.budgies.finance.auth.dto.LoginRequest;
import com.budgies.finance.auth.dto.RegisterRequest;
import com.budgies.finance.auth.dto.UpdateProfileRequest;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.auth.service.AuthService;
import com.budgies.finance.auth.service.SessionAuthentication;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final SessionAuthentication sessionAuthentication;

    public AuthController(AuthService authService, SessionAuthentication sessionAuthentication) {
        this.authService = authService;
        this.sessionAuthentication = sessionAuthentication;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthenticatedUserResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest servletRequest
    ) {
        User user = authService.register(request);
        sessionAuthentication.login(servletRequest, user.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(AuthenticatedUserResponse.from(user));
    }

    @PostMapping("/login")
    public AuthenticatedUserResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest
    ) {
        User user = authService.authenticate(request);
        sessionAuthentication.login(servletRequest, user.getId());
        return AuthenticatedUserResponse.from(user);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest servletRequest) {
        sessionAuthentication.logout(servletRequest);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public AuthenticatedUserResponse currentUser(HttpServletRequest servletRequest) {
        UUID userId = sessionAuthentication.requireUserId(servletRequest);
        return AuthenticatedUserResponse.from(authService.getUser(userId));
    }

    @PatchMapping("/me")
    public AuthenticatedUserResponse updateProfile(
            @Valid @RequestBody UpdateProfileRequest request,
            HttpServletRequest servletRequest
    ) {
        UUID userId = sessionAuthentication.requireUserId(servletRequest);
        return AuthenticatedUserResponse.from(authService.updateProfile(userId, request));
    }

    @PatchMapping("/password")
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest servletRequest
    ) {
        UUID userId = sessionAuthentication.requireUserId(servletRequest);
        authService.changePassword(userId, request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteAccount(
            @Valid @RequestBody DeleteAccountRequest request,
            HttpServletRequest servletRequest
    ) {
        UUID userId = sessionAuthentication.requireUserId(servletRequest);
        authService.deleteAccount(userId, request);
        sessionAuthentication.logout(servletRequest);
        return ResponseEntity.noContent().build();
    }
}

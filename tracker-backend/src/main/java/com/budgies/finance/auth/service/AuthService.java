package com.budgies.finance.auth.service;

import com.budgies.finance.api.ApiException;
import com.budgies.finance.auth.PasswordPolicy;
import com.budgies.finance.auth.dto.ChangePasswordRequest;
import com.budgies.finance.auth.dto.DeleteAccountRequest;
import com.budgies.finance.auth.dto.LoginRequest;
import com.budgies.finance.auth.dto.RegisterRequest;
import com.budgies.finance.auth.dto.UpdateProfileRequest;
import com.budgies.finance.auth.model.User;
import com.budgies.finance.auth.repository.UserRepository;
import com.budgies.finance.banking.service.BankConnectionService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final BankConnectionService bankConnectionService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            BankConnectionService bankConnectionService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.bankConnectionService = bankConnectionService;
    }

    @Transactional
    public User register(RegisterRequest request) {
        String name = normalizeName(request.name());
        String email = normalizeEmail(request.email());
        validatePassword(request.password());

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw emailAlreadyRegistered();
        }

        User user = new User(email, passwordEncoder.encode(request.password()), name);
        return saveUser(user);
    }

    public User authenticate(LoginRequest request) {
        String email = normalizeEmail(request.email());

        return userRepository.findByEmailIgnoreCase(email)
                .filter(user -> passwordEncoder.matches(request.password(), user.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password."));
    }

    public User getUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required."));
    }

    @Transactional
    public User updateProfile(UUID userId, UpdateProfileRequest request) {
        if (request.name() == null && request.email() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Provide a name or email to update.");
        }

        User user = getUser(userId);
        String name = request.name() == null ? user.getName() : normalizeName(request.name());
        String email = request.email() == null ? user.getEmail() : normalizeEmail(request.email());

        if (!email.equals(user.getEmail()) && userRepository.existsByEmailIgnoreCaseAndIdNot(email, userId)) {
            throw emailAlreadyRegistered();
        }

        user.updateProfile(name, email);
        return saveUser(user);
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        User user = getUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }

        validatePassword(request.newPassword());
        user.updatePassword(passwordEncoder.encode(request.newPassword()));
        userRepository.saveAndFlush(user);
    }

    @Transactional
    public void deleteAccount(UUID userId, DeleteAccountRequest request) {
        User user = getUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }

        bankConnectionService.disconnectAllForUser(userId);
        userRepository.delete(user);
        userRepository.flush();
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Name is required.");
        }
        return name.trim();
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email is required.");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private void validatePassword(String password) {
        String error = PasswordPolicy.validate(password);
        if (error != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, error);
        }
    }

    private ApiException emailAlreadyRegistered() {
        return new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
    }

    private ApiException emailAlreadyRegistered(DataIntegrityViolationException cause) {
        return new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.", cause);
    }

    private User saveUser(User user) {
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw emailAlreadyRegistered(exception);
        }
    }
}

package com.budgies.finance.auth.service;

import com.budgies.finance.api.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class SessionAuthentication {

    public static final String USER_ID_ATTRIBUTE = "userId";

    public void login(HttpServletRequest request, UUID userId) {
        HttpSession existingSession = request.getSession(false);
        if (existingSession != null) {
            existingSession.invalidate();
        }

        HttpSession session = request.getSession(true);
        session.setAttribute(USER_ID_ATTRIBUTE, userId);
    }

    public UUID requireUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            throw unauthenticated();
        }

        Object userId;
        try {
            userId = session.getAttribute(USER_ID_ATTRIBUTE);
        } catch (IllegalStateException exception) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required.", exception);
        }
        if (userId instanceof UUID uuid) {
            return uuid;
        }

        session.invalidate();
        throw unauthenticated();
    }

    public void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            try {
                session.invalidate();
            } catch (IllegalStateException ignored) {
            }
        }
    }

    private ApiException unauthenticated() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
    }
}

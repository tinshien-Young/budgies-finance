package com.budgies.finance.auth.dto;

import com.budgies.finance.auth.model.User;

import java.util.UUID;

public record AuthenticatedUserResponse(UUID id, String name, String email) {

    public static AuthenticatedUserResponse from(User user) {
        return new AuthenticatedUserResponse(user.getId(), user.getName(), user.getEmail());
    }
}

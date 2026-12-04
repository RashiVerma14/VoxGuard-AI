package com.voxguard.security;

import jakarta.validation.constraints.NotBlank;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "username is required") String username,
            @NotBlank(message = "password is required") String password
    ) {
    }

    public record LoginResponse(
            String token,
            String tokenType,
            long expiresInMs,
            UserProfile user
    ) {
    }

    public record UserProfile(
            String username,
            String displayName,
            Role role
    ) {
    }
}

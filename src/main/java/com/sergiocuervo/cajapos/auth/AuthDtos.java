package com.sergiocuervo.cajapos.auth;

import com.sergiocuervo.cajapos.user.Role;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {
    }

    public record LoginResponse(String token, String tokenType, Instant expiresAt,
                                String username, String fullName, Role role) {
    }
}

package com.sergiocuervo.cajapos.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class UserDtos {

    private UserDtos() {
    }

    public record CreateUserRequest(
            @NotBlank @Size(min = 3, max = 50)
            @Pattern(regexp = "[a-z0-9._-]+", message = "solo minúsculas, números, punto, guion y guion bajo")
            String username,
            @NotBlank @Size(min = 8, max = 72, message = "debe tener entre 8 y 72 caracteres")
            String password,
            @NotBlank @Size(max = 100) String fullName,
            @NotNull Role role) {
    }

    public record UserResponse(Long id, String username, String fullName, Role role, boolean active,
                               LocalDateTime createdAt) {

        public static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getUsername(), user.getFullName(), user.getRole(),
                    user.isActive(), user.getCreatedAt());
        }
    }
}

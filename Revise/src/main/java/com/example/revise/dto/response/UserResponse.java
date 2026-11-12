package com.example.revise.dto.response;

import com.example.revise.enums.UserRole;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserResponse(
        UUID uuid,
        String email,
        String username,
        String fullName,
        String avatarUrl,
        UserRole role,
        LocalDateTime createdAt,
        LocalDateTime lastLoginAt
) {
}

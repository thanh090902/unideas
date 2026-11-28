package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.UserRole;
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
        Boolean suspended,
        Boolean active,
        LocalDateTime createdAt,
        LocalDateTime lastLoginAt
) {
}

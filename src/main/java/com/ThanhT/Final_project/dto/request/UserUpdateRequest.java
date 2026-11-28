package com.ThanhT.Final_project.dto.request;

import com.ThanhT.Final_project.enums.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UserUpdateRequest(

        @Email
        @NotBlank
        String email,

        @NotBlank
        String fullName,

        // Giong UserCreateRequest - chi cho phep INSTRUCTOR/ADMIN qua man admin nay.
        @NotNull
        UserRole role
) {
}

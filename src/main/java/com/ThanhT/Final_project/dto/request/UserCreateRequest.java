package com.ThanhT.Final_project.dto.request;

import com.ThanhT.Final_project.enums.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UserCreateRequest(

        @Email
        @NotBlank
        String email,

        @NotBlank
        @Size(min = 4, max = 50)
        String username,

        @NotBlank
        @Size(min = 8)
        String password,

        @NotBlank
        String fullName,

        // Only allows INSTRUCTOR/ADMIN - STUDENT accounts must go through the public /auth/register.
        @NotNull
        UserRole role
) {
}

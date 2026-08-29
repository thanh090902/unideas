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

        // Chi cho phep INSTRUCTOR/ADMIN - tai khoan STUDENT phai di qua /auth/register cong khai.
        @NotNull
        UserRole role
) {
}

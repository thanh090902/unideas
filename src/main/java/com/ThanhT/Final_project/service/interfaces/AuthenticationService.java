package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.LoginRequest;
import com.ThanhT.Final_project.dto.request.RegisterRequest;
import com.ThanhT.Final_project.dto.response.AuthResponse;
import com.ThanhT.Final_project.dto.response.UserResponse;

import java.util.UUID;

public interface AuthenticationService {

    UserResponse register(RegisterRequest request);

    void verifyEmail(String token);

    // Reuses register()'s exact verification-email mechanism - called when UserServiceImpl detects
    // the email has just changed (from the user's own profile or from the admin screen), without creating a new token/email template.
    void sendVerificationEmail(UUID userUuid);

    AuthResponse login(LoginRequest request);

    AuthResponse refresh(String refreshToken);

    void logout(String refreshToken);

    UserResponse introspect();
}

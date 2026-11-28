package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.LoginRequest;
import com.ThanhT.Final_project.dto.request.RegisterRequest;
import com.ThanhT.Final_project.dto.response.AuthResponse;
import com.ThanhT.Final_project.dto.response.UserResponse;

import java.util.UUID;

public interface AuthenticationService {

    UserResponse register(RegisterRequest request);

    void verifyEmail(String token);

    // Dung lai dung co che gui mail xac thuc cua register() - goi khi UserServiceImpl phat hien
    // email vua doi (tu profile ca nhan hoac tu man admin), khong tao token/email-template moi.
    void sendVerificationEmail(UUID userUuid);

    AuthResponse login(LoginRequest request);

    AuthResponse refresh(String refreshToken);

    void logout(String refreshToken);

    UserResponse introspect();
}

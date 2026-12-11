package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.request.LoginRequest;
import com.ThanhT.Final_project.dto.request.RefreshRequest;
import com.ThanhT.Final_project.dto.request.RegisterRequest;
import com.ThanhT.Final_project.dto.response.AuthResponse;
import com.ThanhT.Final_project.dto.response.UserResponse;
import com.ThanhT.Final_project.service.interfaces.AuthenticationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthenticationController {

    AuthenticationService authenticationService;

    // ================= REGISTER =================
    @PostMapping("/register")
    public ApiResponse<UserResponse> register(
            @RequestBody @Valid RegisterRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<UserResponse>builder()
                .result(authenticationService.register(request))
                .message("Register successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= LOGIN =================
    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(
            @RequestBody @Valid LoginRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<AuthResponse>builder()
                .result(authenticationService.login(request))
                .message("Login successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= REFRESH =================
    @PostMapping("/refresh")
    public ApiResponse<AuthResponse> refresh(
            @RequestBody @Valid RefreshRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<AuthResponse>builder()
                .result(authenticationService.refresh(request.refreshToken()))
                .message("Refresh token successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= LOGOUT =================
    @PostMapping("/logout")
    public ApiResponse<Void> logout(
            @RequestBody @Valid RefreshRequest request,
            HttpServletRequest http
    ) {
        authenticationService.logout(request.refreshToken());

        return ApiResponse.<Void>builder()
                .message("Logout successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= ME =================
    @GetMapping("/me")
    public ApiResponse<UserResponse> me(HttpServletRequest http) {
        return ApiResponse.<UserResponse>builder()
                .result(authenticationService.introspect())
                .message("Get current user successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}

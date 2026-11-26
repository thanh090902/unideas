package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.request.LoginRequest;
import com.ThanhT.Final_project.dto.request.RefreshRequest;
import com.ThanhT.Final_project.dto.request.RegisterRequest;
import com.ThanhT.Final_project.dto.request.VerifyEmailRequest;
import com.ThanhT.Final_project.dto.request.Web3NonceRequest;
import com.ThanhT.Final_project.dto.request.Web3VerifyRequest;
import com.ThanhT.Final_project.dto.request.WalletLinkNonceRequest;
import com.ThanhT.Final_project.dto.request.WalletLinkVerifyRequest;
import com.ThanhT.Final_project.dto.response.AuthResponse;
import com.ThanhT.Final_project.dto.response.UserResponse;
import com.ThanhT.Final_project.dto.response.WalletNonceResponse;
import com.ThanhT.Final_project.dto.response.WalletStatusResponse;
import com.ThanhT.Final_project.service.interfaces.AuthenticationService;
import com.ThanhT.Final_project.service.interfaces.WalletAuthService;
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
    WalletAuthService walletAuthService;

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

    // ================= VERIFY EMAIL (public) =================
    @PostMapping("/verify-email")
    public ApiResponse<Void> verifyEmail(
            @RequestBody @Valid VerifyEmailRequest request,
            HttpServletRequest http
    ) {
        authenticationService.verifyEmail(request.token());

        return ApiResponse.<Void>builder()
                .message("Account activated successfully")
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

    // ================= WALLET: GET MY STATUS =================
    @GetMapping("/wallet/me")
    public ApiResponse<WalletStatusResponse> walletStatus(HttpServletRequest http) {
        return ApiResponse.<WalletStatusResponse>builder()
                .result(walletAuthService.getMyWallet())
                .message("Get wallet status successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= WALLET LINK: REQUEST NONCE =================
    @PostMapping("/wallet/link/nonce")
    public ApiResponse<WalletNonceResponse> walletLinkNonce(
            @RequestBody @Valid WalletLinkNonceRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<WalletNonceResponse>builder()
                .result(walletAuthService.requestLinkNonce(request))
                .message("Generate wallet link nonce successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= WALLET LINK: VERIFY SIGNATURE =================
    @PostMapping("/wallet/link/verify")
    public ApiResponse<Void> walletLinkVerify(
            @RequestBody @Valid WalletLinkVerifyRequest request,
            HttpServletRequest http
    ) {
        walletAuthService.verifyLink(request);

        return ApiResponse.<Void>builder()
                .message("Link wallet successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= WEB3 LOGIN: REQUEST NONCE (public) =================
    @PostMapping("/web3/nonce")
    public ApiResponse<WalletNonceResponse> web3Nonce(
            @RequestBody @Valid Web3NonceRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<WalletNonceResponse>builder()
                .result(walletAuthService.requestWeb3Nonce(request))
                .message("Generate web3 login nonce successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= WEB3 LOGIN: VERIFY SIGNATURE (public) =================
    @PostMapping("/web3/verify")
    public ApiResponse<AuthResponse> web3Verify(
            @RequestBody @Valid Web3VerifyRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<AuthResponse>builder()
                .result(walletAuthService.verifyWeb3Login(request))
                .message("Login via wallet successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}

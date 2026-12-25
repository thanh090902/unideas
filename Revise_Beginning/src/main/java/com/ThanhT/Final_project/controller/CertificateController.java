package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.response.CertificateSummaryResponse;
import com.ThanhT.Final_project.dto.response.CertificateVerifyItemResponse;
import com.ThanhT.Final_project.service.interfaces.CertificateService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/certificates")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CertificateController {

    CertificateService certificateService;

    // ================= MY CERTIFICATES =================
    @GetMapping("/mine")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<List<CertificateSummaryResponse>> mine(HttpServletRequest http) {
        return ApiResponse.<List<CertificateSummaryResponse>>builder()
                .result(certificateService.listMine())
                .message("Get my certificates successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= VERIFY BY WALLET (public, no login required) =================
    @GetMapping("/verify")
    public ApiResponse<List<CertificateVerifyItemResponse>> verify(
            @RequestParam String wallet,
            HttpServletRequest http
    ) {
        return ApiResponse.<List<CertificateVerifyItemResponse>>builder()
                .result(certificateService.verifyByWallet(wallet))
                .message("Verify certificates successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= RETRY MINT (admin) =================
    @PostMapping("/{id}/retry-mint")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<Void> retryMint(
            @PathVariable UUID id,
            HttpServletRequest http
    ) {
        certificateService.retryMint(id);

        return ApiResponse.<Void>builder()
                .message("Retry mint requested successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}

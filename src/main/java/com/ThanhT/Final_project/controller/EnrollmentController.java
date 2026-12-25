package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.response.EnrollmentResponse;
import com.ThanhT.Final_project.service.interfaces.EnrollmentService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class EnrollmentController {

    EnrollmentService enrollmentService;

    // ================= ENROLL (free course) =================
    @PostMapping("/courses/{uuid}/enroll")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<EnrollmentResponse> enroll(
            @PathVariable UUID uuid,
            HttpServletRequest http
    ) {
        return ApiResponse.<EnrollmentResponse>builder()
                .result(enrollmentService.enrollFree(uuid))
                .message("Enroll course successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= MY ENROLLMENTS =================
    @GetMapping("/enrollments/mine")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<List<EnrollmentResponse>> mine(HttpServletRequest http) {
        return ApiResponse.<List<EnrollmentResponse>>builder()
                .result(enrollmentService.myEnrollments())
                .message("Get my enrollments successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}

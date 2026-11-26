package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.response.AdminOverviewResponse;
import com.ThanhT.Final_project.dto.response.CourseStatsResponse;
import com.ThanhT.Final_project.service.interfaces.AdminStatsService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/admin/stats")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminStatsController {

    AdminStatsService adminStatsService;

    // ================= OVERVIEW =================
    @GetMapping("/overview")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<AdminOverviewResponse> overview(HttpServletRequest http) {
        return ApiResponse.<AdminOverviewResponse>builder()
                .result(adminStatsService.getOverview())
                .message("Get platform overview successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= PER-COURSE STATS =================
    @GetMapping("/courses")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<List<CourseStatsResponse>> courses(HttpServletRequest http) {
        return ApiResponse.<List<CourseStatsResponse>>builder()
                .result(adminStatsService.getCourseStats())
                .message("Get course stats successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= EXPORT PDF REPORT =================
    @GetMapping(value = "/report.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<byte[]> reportPdf() {
        byte[] pdf = adminStatsService.generateReportPdf();

        String filename = "unideas-statistics-report-" + LocalDate.now() + ".pdf";

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(pdf);
    }
}

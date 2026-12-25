package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.request.ExamAnswerRequest;
import com.ThanhT.Final_project.dto.request.ExamCreateRequest;
import com.ThanhT.Final_project.dto.request.ProctorEventRequest;
import com.ThanhT.Final_project.dto.response.*;
import com.ThanhT.Final_project.service.interfaces.ExamService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

// Not using a single shared @RequestMapping: managing/listing exams lives under
// /courses/{uuid}/exams, while taking/submitting an exam lives at /exams/... (same pattern
// as QuizController).
@RestController
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ExamController {

    ExamService examService;

    // ================= CREATE OR UPDATE EXAM =================
    @PostMapping("/courses/{uuid}/exams")
    @PreAuthorize("hasAuthority('ROLE_INSTRUCTOR')")
    public ApiResponse<ExamResponse> createOrUpdate(
            @PathVariable UUID uuid,
            @RequestBody @Valid ExamCreateRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<ExamResponse>builder()
                .result(examService.createOrUpdate(uuid, request))
                .message("Save exam successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= LIST EXAMS FOR STUDENT =================
    @GetMapping("/courses/{uuid}/exams")
    public ApiResponse<List<ExamListItemResponse>> list(
            @PathVariable UUID uuid,
            HttpServletRequest http
    ) {
        return ApiResponse.<List<ExamListItemResponse>>builder()
                .result(examService.listForStudent(uuid))
                .message("Get exams successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= GET FOR EDIT (instructor, includes correct answers) =================
    @GetMapping("/exams/{id}")
    @PreAuthorize("hasAuthority('ROLE_INSTRUCTOR')")
    public ApiResponse<ExamDetailResponse> getForEdit(
            @PathVariable UUID id,
            HttpServletRequest http
    ) {
        return ApiResponse.<ExamDetailResponse>builder()
                .result(examService.getForEdit(id))
                .message("Get exam successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= START ATTEMPT =================
    @PostMapping("/exams/{id}/start")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<ExamStartResponse> start(
            @PathVariable UUID id,
            HttpServletRequest http
    ) {
        return ApiResponse.<ExamStartResponse>builder()
                .result(examService.start(id))
                .message("Start exam attempt successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= ANSWER CURRENT QUESTION =================
    @PostMapping("/exams/attempts/{id}/answer")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<ExamAnswerResultResponse> answer(
            @PathVariable UUID id,
            @RequestBody @Valid ExamAnswerRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<ExamAnswerResultResponse>builder()
                .result(examService.answer(id, request))
                .message("Record answer successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= SUBMIT ATTEMPT =================
    @PostMapping("/exams/attempts/{id}/submit")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<ExamSubmitResultResponse> submit(
            @PathVariable UUID id,
            HttpServletRequest http
    ) {
        return ApiResponse.<ExamSubmitResultResponse>builder()
                .result(examService.submit(id))
                .message("Submit exam attempt successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= PROCTOR EVENT (fire-and-forget) =================
    @PostMapping("/exams/attempts/{id}/proctor-event")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<Void> proctorEvent(
            @PathVariable UUID id,
            @RequestBody @Valid ProctorEventRequest request,
            HttpServletRequest http
    ) {
        examService.recordProctorEvent(id, request);

        return ApiResponse.<Void>builder()
                .message("Record proctor event successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= INSTRUCTOR DASHBOARD =================
    @GetMapping("/exams/{id}/attempts")
    @PreAuthorize("hasAuthority('ROLE_INSTRUCTOR')")
    public ApiResponse<List<ExamAttemptSummaryResponse>> instructorAttempts(
            @PathVariable UUID id,
            HttpServletRequest http
    ) {
        return ApiResponse.<List<ExamAttemptSummaryResponse>>builder()
                .result(examService.instructorAttempts(id))
                .message("Get exam attempts successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}

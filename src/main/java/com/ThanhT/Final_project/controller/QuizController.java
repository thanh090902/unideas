package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.request.QuizCreateRequest;
import com.ThanhT.Final_project.dto.request.QuizSubmitRequest;
import com.ThanhT.Final_project.dto.response.QuizAttemptResultResponse;
import com.ThanhT.Final_project.dto.response.QuizResponse;
import com.ThanhT.Final_project.service.interfaces.QuizService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

// Not using a single shared @RequestMapping for the whole class because the two route groups
// don't share a prefix: managing a quiz lives under /courses/{uuid}/videos/{videoId}/quiz, but
// submitting an attempt lives at /quiz/{quizId}/attempts.
@RestController
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class QuizController {

    QuizService quizService;

    // ================= CREATE OR UPDATE QUIZ =================
    @PostMapping("/courses/{uuid}/videos/{videoId}/quiz")
    @PreAuthorize("hasAuthority('ROLE_INSTRUCTOR')")
    public ApiResponse<QuizResponse> createOrUpdate(
            @PathVariable UUID uuid,
            @PathVariable Long videoId,
            @RequestBody @Valid QuizCreateRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<QuizResponse>builder()
                .result(quizService.createOrUpdate(uuid, videoId, request))
                .message("Save quiz successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= GET QUIZ FOR VIEWING =================
    @GetMapping("/courses/{uuid}/videos/{videoId}/quiz")
    public ApiResponse<QuizResponse> get(
            @PathVariable UUID uuid,
            @PathVariable Long videoId,
            HttpServletRequest http
    ) {
        return ApiResponse.<QuizResponse>builder()
                .result(quizService.getForViewing(uuid, videoId))
                .message("Get quiz successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= SUBMIT ATTEMPT =================
    @PostMapping("/quiz/{quizId}/attempts")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<QuizAttemptResultResponse> submit(
            @PathVariable Long quizId,
            @RequestBody @Valid QuizSubmitRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<QuizAttemptResultResponse>builder()
                .result(quizService.submitAttempt(quizId, request))
                .message("Submit quiz successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}

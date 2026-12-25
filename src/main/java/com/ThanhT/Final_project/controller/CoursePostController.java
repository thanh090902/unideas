package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.request.AttachmentPresignRequest;
import com.ThanhT.Final_project.dto.request.PostCreateRequest;
import com.ThanhT.Final_project.dto.request.PostModerateRequest;
import com.ThanhT.Final_project.dto.response.AttachmentPresignResponse;
import com.ThanhT.Final_project.dto.response.PostResponse;
import com.ThanhT.Final_project.service.interfaces.CoursePostService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

// Not using a single shared @RequestMapping: creating/viewing posts lives under
// /courses/{uuid}/posts, while moderation lives at /posts/{id}/moderate (same pattern as
// QuizController/ExamController).
@RestController
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CoursePostController {

    CoursePostService coursePostService;

    // ================= CREATE POST =================
    @PostMapping("/courses/{uuid}/posts")
    public ApiResponse<PostResponse> create(
            @PathVariable UUID uuid,
            @RequestBody @Valid PostCreateRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<PostResponse>builder()
                .result(coursePostService.create(uuid, request))
                .message("Create post successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= LIST POSTS =================
    @GetMapping("/courses/{uuid}/posts")
    public ApiResponse<List<PostResponse>> list(
            @PathVariable UUID uuid,
            HttpServletRequest http
    ) {
        return ApiResponse.<List<PostResponse>>builder()
                .result(coursePostService.list(uuid))
                .message("Get posts successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= ATTACHMENT: PRESIGN UPLOAD (shared by post + comment) =================
    @PostMapping("/posts/attachments/presign")
    public ApiResponse<AttachmentPresignResponse> presignAttachment(
            @RequestBody @Valid AttachmentPresignRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<AttachmentPresignResponse>builder()
                .result(coursePostService.presignAttachment(request))
                .message("Presign attachment upload successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= MODERATE (override the AI's decision) =================
    @PatchMapping("/posts/{id}/moderate")
    @PreAuthorize("hasAnyAuthority('ROLE_INSTRUCTOR', 'ROLE_ADMIN')")
    public ApiResponse<PostResponse> moderate(
            @PathVariable UUID id,
            @RequestBody @Valid PostModerateRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<PostResponse>builder()
                .result(coursePostService.moderate(id, request))
                .message("Moderate post successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}

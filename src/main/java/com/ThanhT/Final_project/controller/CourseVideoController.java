package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.request.VideoCompleteRequest;
import com.ThanhT.Final_project.dto.request.VideoPresignRequest;
import com.ThanhT.Final_project.dto.request.VideoProgressRequest;
import com.ThanhT.Final_project.dto.request.VideoUpdateRequest;
import com.ThanhT.Final_project.dto.response.CourseVideoResponse;
import com.ThanhT.Final_project.dto.response.EnrollmentResponse;
import com.ThanhT.Final_project.dto.response.VideoPresignResponse;
import com.ThanhT.Final_project.service.interfaces.CourseVideoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/courses/{uuid}/videos")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CourseVideoController {

    CourseVideoService courseVideoService;

    // ================= PRESIGN UPLOAD =================
    @PostMapping("/presign")
    @PreAuthorize("hasAuthority('ROLE_INSTRUCTOR')")
    public ApiResponse<VideoPresignResponse> presign(
            @PathVariable UUID uuid,
            @RequestBody @Valid VideoPresignRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<VideoPresignResponse>builder()
                .result(courseVideoService.requestUpload(uuid, request))
                .message("Presign video upload successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= COMPLETE UPLOAD =================
    @PatchMapping("/{videoId}/complete")
    @PreAuthorize("hasAuthority('ROLE_INSTRUCTOR')")
    public ApiResponse<CourseVideoResponse> complete(
            @PathVariable UUID uuid,
            @PathVariable Long videoId,
            @RequestBody @Valid VideoCompleteRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<CourseVideoResponse>builder()
                .result(courseVideoService.completeUpload(uuid, videoId, request))
                .message("Complete video upload successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= UPDATE (edit title) =================
    @PatchMapping("/{videoId}")
    @PreAuthorize("hasAuthority('ROLE_INSTRUCTOR')")
    public ApiResponse<CourseVideoResponse> update(
            @PathVariable UUID uuid,
            @PathVariable Long videoId,
            @RequestBody @Valid VideoUpdateRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<CourseVideoResponse>builder()
                .result(courseVideoService.updateVideo(uuid, videoId, request))
                .message("Update video successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= DELETE =================
    @DeleteMapping("/{videoId}")
    @PreAuthorize("hasAuthority('ROLE_INSTRUCTOR')")
    public ApiResponse<Void> delete(
            @PathVariable UUID uuid,
            @PathVariable Long videoId,
            HttpServletRequest http
    ) {
        courseVideoService.deleteVideo(uuid, videoId);

        return ApiResponse.<Void>builder()
                .message("Delete video successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= LIST FOR VIEWING =================
    @GetMapping
    public ApiResponse<List<CourseVideoResponse>> list(
            @PathVariable UUID uuid,
            HttpServletRequest http
    ) {
        return ApiResponse.<List<CourseVideoResponse>>builder()
                .result(courseVideoService.listForViewing(uuid))
                .message("Get course videos successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= PROGRESS =================
    @PostMapping("/{videoId}/progress")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<EnrollmentResponse> progress(
            @PathVariable UUID uuid,
            @PathVariable Long videoId,
            @RequestBody @Valid VideoProgressRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<EnrollmentResponse>builder()
                .result(courseVideoService.recordProgress(uuid, videoId, request))
                .message("Update video progress successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}

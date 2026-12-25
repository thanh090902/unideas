package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.request.CourseCreateRequest;
import com.ThanhT.Final_project.dto.request.CourseUpdateRequest;
import com.ThanhT.Final_project.dto.response.CourseDetailResponse;
import com.ThanhT.Final_project.dto.response.CourseSummaryResponse;
import com.ThanhT.Final_project.dto.response.PageResponse;
import com.ThanhT.Final_project.dto.response.ThumbnailPresignResponse;
import com.ThanhT.Final_project.enums.CourseStatus;
import com.ThanhT.Final_project.service.interfaces.CheerService;
import com.ThanhT.Final_project.service.interfaces.CourseService;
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
@RequestMapping("/courses")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CourseController {

    CourseService courseService;
    CheerService cheerService;

    // ================= SEARCH =================
    @GetMapping
    public ApiResponse<PageResponse<CourseSummaryResponse>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            HttpServletRequest http
    ) {
        return ApiResponse.<PageResponse<CourseSummaryResponse>>builder()
                .result(courseService.search(keyword, category, page, size))
                .message("Search courses successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= MY COURSES (instructor) =================
    @GetMapping("/mine")
    @PreAuthorize("hasAuthority('ROLE_INSTRUCTOR')")
    public ApiResponse<List<CourseSummaryResponse>> mine(HttpServletRequest http) {
        return ApiResponse.<List<CourseSummaryResponse>>builder()
                .result(courseService.myCourses())
                .message("Get my courses successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= DETAIL =================
    @GetMapping("/{uuid}")
    public ApiResponse<CourseDetailResponse> detail(
            @PathVariable UUID uuid,
            HttpServletRequest http
    ) {
        return ApiResponse.<CourseDetailResponse>builder()
                .result(courseService.getDetail(uuid))
                .message("Get course detail successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= CREATE =================
    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_INSTRUCTOR')")
    public ApiResponse<CourseSummaryResponse> create(
            @RequestBody @Valid CourseCreateRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<CourseSummaryResponse>builder()
                .result(courseService.create(request))
                .message("Create course successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= ADMIN SEARCH (any course, regardless of status/owner) =================
    @GetMapping("/admin")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<PageResponse<CourseSummaryResponse>> adminSearch(
            @RequestParam(required = false) CourseStatus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long category,
            @RequestParam(required = false) UUID instructor,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest http
    ) {
        return ApiResponse.<PageResponse<CourseSummaryResponse>>builder()
                .result(courseService.adminSearch(status, keyword, category, instructor, page, size))
                .message("Get admin course list successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= UPDATE =================
    @PatchMapping("/{uuid}")
    @PreAuthorize("hasAnyAuthority('ROLE_INSTRUCTOR', 'ROLE_ADMIN')")
    public ApiResponse<CourseSummaryResponse> update(
            @PathVariable UUID uuid,
            @RequestBody @Valid CourseUpdateRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<CourseSummaryResponse>builder()
                .result(courseService.update(uuid, request))
                .message("Update course successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= THUMBNAIL: PRESIGN UPLOAD =================
    @PostMapping("/{uuid}/thumbnail/presign")
    @PreAuthorize("hasAnyAuthority('ROLE_INSTRUCTOR', 'ROLE_ADMIN')")
    public ApiResponse<ThumbnailPresignResponse> presignThumbnail(
            @PathVariable UUID uuid,
            HttpServletRequest http
    ) {
        return ApiResponse.<ThumbnailPresignResponse>builder()
                .result(courseService.requestThumbnailUpload(uuid))
                .message("Presign thumbnail upload successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= THUMBNAIL: COMPLETE UPLOAD =================
    @PatchMapping("/{uuid}/thumbnail/complete")
    @PreAuthorize("hasAnyAuthority('ROLE_INSTRUCTOR', 'ROLE_ADMIN')")
    public ApiResponse<CourseSummaryResponse> completeThumbnail(
            @PathVariable UUID uuid,
            HttpServletRequest http
    ) {
        return ApiResponse.<CourseSummaryResponse>builder()
                .result(courseService.completeThumbnailUpload(uuid))
                .message("Complete thumbnail upload successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= PUBLISH =================
    @PatchMapping("/{uuid}/publish")
    @PreAuthorize("hasAnyAuthority('ROLE_INSTRUCTOR', 'ROLE_ADMIN')")
    public ApiResponse<CourseSummaryResponse> publish(
            @PathVariable UUID uuid,
            HttpServletRequest http
    ) {
        return ApiResponse.<CourseSummaryResponse>builder()
                .result(courseService.publish(uuid))
                .message("Publish course successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= UNPUBLISH =================
    @PatchMapping("/{uuid}/unpublish")
    @PreAuthorize("hasAnyAuthority('ROLE_INSTRUCTOR', 'ROLE_ADMIN')")
    public ApiResponse<CourseSummaryResponse> unpublish(
            @PathVariable UUID uuid,
            HttpServletRequest http
    ) {
        return ApiResponse.<CourseSummaryResponse>builder()
                .result(courseService.unpublish(uuid))
                .message("Unpublish course successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= ARCHIVE (admin, soft delete) =================
    @PatchMapping("/{uuid}/archive")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<CourseSummaryResponse> archive(
            @PathVariable UUID uuid,
            HttpServletRequest http
    ) {
        return ApiResponse.<CourseSummaryResponse>builder()
                .result(courseService.archive(uuid))
                .message("Archive course successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= UNARCHIVE =================
    @PatchMapping("/{uuid}/unarchive")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<CourseSummaryResponse> unarchive(
            @PathVariable UUID uuid,
            HttpServletRequest http
    ) {
        return ApiResponse.<CourseSummaryResponse>builder()
                .result(courseService.unarchive(uuid))
                .message("Unarchive course successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= CHEER (cheer on all enrolled students) =================
    @PostMapping("/{uuid}/cheer")
    @PreAuthorize("hasAnyAuthority('ROLE_INSTRUCTOR', 'ROLE_ADMIN')")
    public ApiResponse<Void> cheer(@PathVariable UUID uuid, HttpServletRequest http) {
        cheerService.cheer(uuid);

        return ApiResponse.<Void>builder()
                .message("Cheer sent successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}

package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.request.RatingRequest;
import com.ThanhT.Final_project.dto.response.PageResponse;
import com.ThanhT.Final_project.dto.response.RatingResponse;
import com.ThanhT.Final_project.dto.response.RatingSummaryResponse;
import com.ThanhT.Final_project.service.interfaces.CourseRatingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/courses/{courseUuid}/ratings")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CourseRatingController {

    CourseRatingService courseRatingService;

    // ================= UPSERT (student who has completed the course) =================
    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<RatingResponse> upsert(
            @PathVariable UUID courseUuid,
            @RequestBody @Valid RatingRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<RatingResponse>builder()
                .result(courseRatingService.upsertRating(courseUuid, request))
                .message("Rating saved successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= SUMMARY (public) =================
    @GetMapping("/summary")
    public ApiResponse<RatingSummaryResponse> summary(@PathVariable UUID courseUuid, HttpServletRequest http) {
        return ApiResponse.<RatingSummaryResponse>builder()
                .result(courseRatingService.getSummary(courseUuid))
                .message("Get rating summary successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= LIST (public, paginated) =================
    @GetMapping
    public ApiResponse<PageResponse<RatingResponse>> list(
            @PathVariable UUID courseUuid,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            HttpServletRequest http
    ) {
        return ApiResponse.<PageResponse<RatingResponse>>builder()
                .result(PageResponse.of(courseRatingService.listRatings(courseUuid, page, size)))
                .message("Get ratings successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= MY RATING =================
    @GetMapping("/mine")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ApiResponse<RatingResponse> mine(@PathVariable UUID courseUuid, HttpServletRequest http) {
        return ApiResponse.<RatingResponse>builder()
                .result(courseRatingService.getMyRating(courseUuid))
                .message("Get my rating successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}

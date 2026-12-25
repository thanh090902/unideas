package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.CourseCreateRequest;
import com.ThanhT.Final_project.dto.request.CourseUpdateRequest;
import com.ThanhT.Final_project.dto.response.CourseDetailResponse;
import com.ThanhT.Final_project.dto.response.CourseSummaryResponse;
import com.ThanhT.Final_project.dto.response.PageResponse;
import com.ThanhT.Final_project.dto.response.ThumbnailPresignResponse;
import com.ThanhT.Final_project.enums.CourseStatus;

import java.util.List;
import java.util.UUID;

public interface CourseService {

    PageResponse<CourseSummaryResponse> search(String keyword, Long categoryId, int page, int size);

    List<CourseSummaryResponse> myCourses();

    CourseDetailResponse getDetail(UUID uuid);

    CourseSummaryResponse create(CourseCreateRequest request);

    CourseSummaryResponse update(UUID uuid, CourseUpdateRequest request);

    CourseSummaryResponse publish(UUID uuid);

    CourseSummaryResponse unpublish(UUID uuid);

    CourseSummaryResponse archive(UUID uuid);

    CourseSummaryResponse unarchive(UUID uuid);

    ThumbnailPresignResponse requestThumbnailUpload(UUID uuid);

    CourseSummaryResponse completeThumbnailUpload(UUID uuid);

    // Admin: every course regardless of status/owner (see CourseRepository.adminSearch).
    PageResponse<CourseSummaryResponse> adminSearch(
            CourseStatus status, String keyword, Long categoryId, UUID instructorUuid, int page, int size);
}

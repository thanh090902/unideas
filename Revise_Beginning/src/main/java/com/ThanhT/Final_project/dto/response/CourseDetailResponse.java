package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.CourseStatus;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CourseDetailResponse(
        UUID uuid,
        String title,
        String slug,
        String description,
        String thumbnailUrl,
        String categoryName,
        UUID instructorUuid,
        String instructorName,
        CourseStatus status,
        BigDecimal price,
        String currency,
        boolean isFree,
        Integer completionThresholdPercent,
        boolean strictProgressEnabled,
        List<CourseVideoResponse> videos,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}

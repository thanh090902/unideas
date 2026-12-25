package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.CourseStatus;

import java.math.BigDecimal;
import java.util.UUID;

public record CourseSummaryResponse(
        UUID uuid,
        String title,
        String slug,
        String thumbnailUrl,
        String categoryName,
        UUID instructorUuid,
        String instructorName,
        CourseStatus status,
        BigDecimal price,
        String currency,
        boolean isFree
) {
}

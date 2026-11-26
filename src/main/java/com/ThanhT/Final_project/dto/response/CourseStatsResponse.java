package com.ThanhT.Final_project.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record CourseStatsResponse(
        UUID courseUuid,
        String title,
        String instructorName,
        long memberCount,
        long postCount,
        double avgRating,
        long ratingCount,
        LocalDateTime createdAt
) {
}

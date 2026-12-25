package com.ThanhT.Final_project.dto.response;

import java.util.List;

public record AdminOverviewResponse(
        long totalCourses,
        long totalStudents,
        long totalInstructors,
        long totalPosts,
        long totalRatings,
        double platformAvgRating,
        List<CourseStatsResponse> topByMembers,
        List<CourseStatsResponse> topByPosts,
        // Only ranks courses with >= MIN_RATINGS_FOR_RANKING ratings, to avoid a single 5-star rating
        // jumping to the top of the "most loved" table (see AdminStatsServiceImpl.MIN_RATINGS_FOR_RANKING).
        List<CourseStatsResponse> topRated
) {
}

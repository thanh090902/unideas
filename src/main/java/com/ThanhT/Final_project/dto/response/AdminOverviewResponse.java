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
        // Chi xep hang khoa hoc co >= MIN_RATINGS_FOR_RANKING rating de tranh 1 rating 5 sao duy nhat
        // nhay len dau bang "yeu thich nhat" (xem AdminStatsServiceImpl.MIN_RATINGS_FOR_RANKING).
        List<CourseStatsResponse> topRated
) {
}

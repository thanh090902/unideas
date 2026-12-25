package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.RatingRequest;
import com.ThanhT.Final_project.dto.response.RatingResponse;
import com.ThanhT.Final_project.dto.response.RatingSummaryResponse;
import org.springframework.data.domain.Page;

import java.util.UUID;

public interface CourseRatingService {

    // A student rates a completed course (enrollment.completedAt != null) - upserts by the (course,
    // user) pair: updates the stars/comment if one already exists, creates a new one otherwise (see
    // CourseRatingServiceImpl).
    RatingResponse upsertRating(UUID courseUuid, RatingRequest request);

    RatingSummaryResponse getSummary(UUID courseUuid);

    Page<RatingResponse> listRatings(UUID courseUuid, int page, int size);

    // Returns null (doesn't throw) when the student hasn't rated yet - used so the frontend knows whether to show a create or edit form.
    RatingResponse getMyRating(UUID courseUuid);
}

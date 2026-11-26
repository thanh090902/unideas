package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.RatingRequest;
import com.ThanhT.Final_project.dto.response.RatingResponse;
import com.ThanhT.Final_project.dto.response.RatingSummaryResponse;
import org.springframework.data.domain.Page;

import java.util.UUID;

public interface CourseRatingService {

    // Hoc vien rate 1 khoa hoc da hoan thanh (enrollment.completedAt != null) - upsert theo cap
    // (course, user): da co thi sua lai sao/comment, chua co thi tao moi (xem CourseRatingServiceImpl).
    RatingResponse upsertRating(UUID courseUuid, RatingRequest request);

    RatingSummaryResponse getSummary(UUID courseUuid);

    Page<RatingResponse> listRatings(UUID courseUuid, int page, int size);

    // Tra null (khong throw) khi hoc vien chua rate - dung de frontend biet hien form tao moi hay sua.
    RatingResponse getMyRating(UUID courseUuid);
}

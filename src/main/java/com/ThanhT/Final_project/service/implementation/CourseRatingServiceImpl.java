package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.RatingRequest;
import com.ThanhT.Final_project.dto.response.RatingResponse;
import com.ThanhT.Final_project.dto.response.RatingSummaryResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.course.CourseRatingEntity;
import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.RatingMapper;
import com.ThanhT.Final_project.repositories.course.CourseRatingRepository;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.service.interfaces.CourseRatingService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CourseRatingServiceImpl implements CourseRatingService {

    CourseRepository courseRepository;
    CourseRatingRepository courseRatingRepository;
    EnrollmentRepository enrollmentRepository;
    CurrentUserProvider currentUserProvider;
    RatingMapper ratingMapper;

    // ================= UPSERT RATING =================
    @Override
    @Transactional
    public RatingResponse upsertRating(UUID courseUuid, RatingRequest request) {

        CourseEntity course = courseRepository.findByUuid(courseUuid)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        UserEntity currentUser = currentUserProvider.getCurrentUser();

        EnrollmentEntity enrollment = enrollmentRepository.findByUserIdAndCourseId(currentUser.getId(), course.getId())
                .orElseThrow(() -> new AppException(ErrorCode.NOT_ENROLLED));
        if (enrollment.getCompletedAt() == null) {
            throw new AppException(ErrorCode.RATING_COURSE_NOT_COMPLETED);
        }

        CourseRatingEntity entity = courseRatingRepository.findByCourse_IdAndUser_Id(course.getId(), currentUser.getId())
                .orElseGet(() -> {
                    CourseRatingEntity created = new CourseRatingEntity();
                    created.setCourse(course);
                    created.setUser(currentUser);
                    return created;
                });
        entity.setRating(request.rating());
        entity.setComment(request.comment());
        courseRatingRepository.save(entity);

        return ratingMapper.toResponse(entity);
    }

    // ================= SUMMARY (public - shown on the course page / admin stats) =================
    @Override
    public RatingSummaryResponse getSummary(UUID courseUuid) {

        CourseEntity course = courseRepository.findByUuid(courseUuid)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        var ratings = courseRatingRepository.findByCourse_Id(course.getId());

        Map<Integer, Long> distribution = new HashMap<>();
        for (int star = 1; star <= 5; star++) distribution.put(star, 0L);
        double sum = 0;
        for (var rating : ratings) {
            distribution.merge(rating.getRating(), 1L, Long::sum);
            sum += rating.getRating();
        }

        long count = ratings.size();
        double average = count == 0 ? 0.0 : sum / count;

        return new RatingSummaryResponse(average, count, distribution);
    }

    // ================= LIST (public, paginated - shows reviews on the course page) =================
    // @Transactional: RatingMapper reads entity.getUser() (FetchType.LAZY) - without a transaction
    // wrapping it, the Hibernate session closes right after the repository returns its result, and
    // accessing the lazy field afterward throws LazyInitializationException (a real bug found during
    // production testing - see 6.4/TESTING.md).
    @Override
    @Transactional
    public Page<RatingResponse> listRatings(UUID courseUuid, int page, int size) {
        return courseRatingRepository.findByCourse_UuidOrderByCreatedAtDesc(courseUuid, PageRequest.of(page, size))
                .map(ratingMapper::toResponse);
    }

    // ================= MY RATING (so the frontend knows whether to show a create or edit form) =================
    // @Transactional: same reason as listRatings - RatingMapper accesses entity.getUser() lazily.
    @Override
    @Transactional
    public RatingResponse getMyRating(UUID courseUuid) {

        CourseEntity course = courseRepository.findByUuid(courseUuid)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        UserEntity currentUser = currentUserProvider.getCurrentUser();

        return courseRatingRepository.findByCourse_IdAndUser_Id(course.getId(), currentUser.getId())
                .map(ratingMapper::toResponse)
                .orElse(null);
    }
}

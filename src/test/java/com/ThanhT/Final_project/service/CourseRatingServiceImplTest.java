package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.RatingRequest;
import com.ThanhT.Final_project.dto.response.RatingResponse;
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
import com.ThanhT.Final_project.service.implementation.CourseRatingServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseRatingServiceImplTest {

    @Mock
    CourseRepository courseRepository;
    @Mock
    CourseRatingRepository courseRatingRepository;
    @Mock
    EnrollmentRepository enrollmentRepository;
    @Mock
    CurrentUserProvider currentUserProvider;

    RatingMapper ratingMapper = new RatingMapper();

    CourseRatingServiceImpl courseRatingService;

    UUID courseUuid = UUID.randomUUID();
    UserEntity student;
    CourseEntity course;

    @BeforeEach
    void setUp() {
        courseRatingService = new CourseRatingServiceImpl(
                courseRepository, courseRatingRepository, enrollmentRepository, currentUserProvider, ratingMapper
        );

        student = new UserEntity();
        student.setId(2L);
        student.setUuid(UUID.randomUUID());
        student.setFullName("Student A");

        course = new CourseEntity();
        course.setId(10L);
        course.setUuid(courseUuid);
    }

    @Test
    void upsertRating_createsNewRating_whenNoneExistsYet_andCourseCompleted() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(2L, 10L)).thenReturn(Optional.of(completedEnrollment()));
        when(courseRatingRepository.findByCourse_IdAndUser_Id(10L, 2L)).thenReturn(Optional.empty());
        when(courseRatingRepository.save(any(CourseRatingEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RatingResponse response = courseRatingService.upsertRating(courseUuid, new RatingRequest(5, "Great course!"));

        assertThat(response.rating()).isEqualTo(5);
        assertThat(response.comment()).isEqualTo("Great course!");
        verify(courseRatingRepository).save(any(CourseRatingEntity.class));
    }

    @Test
    void upsertRating_updatesExistingRating_whenAlreadyRated() {
        CourseRatingEntity existing = new CourseRatingEntity();
        existing.setCourse(course);
        existing.setUser(student);
        existing.setRating(3);
        existing.setComment("Okay");

        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(2L, 10L)).thenReturn(Optional.of(completedEnrollment()));
        when(courseRatingRepository.findByCourse_IdAndUser_Id(10L, 2L)).thenReturn(Optional.of(existing));
        when(courseRatingRepository.save(any(CourseRatingEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RatingResponse response = courseRatingService.upsertRating(courseUuid, new RatingRequest(5, "Changed my mind, excellent!"));

        assertThat(response.rating()).isEqualTo(5);
        assertThat(response.comment()).isEqualTo("Changed my mind, excellent!");
        verify(courseRatingRepository, never()).save(argThat(e -> e != existing));
    }

    @Test
    void upsertRating_throws_whenCourseNotCompleted() {
        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setUser(student);
        enrollment.setCourse(course);
        enrollment.setCompletedAt(null);

        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(2L, 10L)).thenReturn(Optional.of(enrollment));

        assertThatThrownBy(() -> courseRatingService.upsertRating(courseUuid, new RatingRequest(4, null)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.RATING_COURSE_NOT_COMPLETED);

        verify(courseRatingRepository, never()).save(any());
    }

    @Test
    void upsertRating_throws_whenNotEnrolled() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(2L, 10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> courseRatingService.upsertRating(courseUuid, new RatingRequest(4, null)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.NOT_ENROLLED);
    }

    @Test
    void getSummary_returnsZeroAverage_whenNoRatingsYet() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(courseRatingRepository.findByCourse_Id(10L)).thenReturn(List.of());

        var summary = courseRatingService.getSummary(courseUuid);

        assertThat(summary.count()).isZero();
        assertThat(summary.average()).isZero();
        assertThat(summary.distribution().values()).allMatch(v -> v == 0L);
    }

    @Test
    void getSummary_computesAverageAndDistribution_acrossMultipleRatings() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(courseRatingRepository.findByCourse_Id(10L)).thenReturn(List.of(
                ratingOf(5), ratingOf(5), ratingOf(3)
        ));

        var summary = courseRatingService.getSummary(courseUuid);

        assertThat(summary.count()).isEqualTo(3);
        assertThat(summary.average()).isCloseTo(13.0 / 3, org.assertj.core.data.Offset.offset(0.0001));
        assertThat(summary.distribution().get(5)).isEqualTo(2L);
        assertThat(summary.distribution().get(3)).isEqualTo(1L);
    }

    private EnrollmentEntity completedEnrollment() {
        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setUser(student);
        enrollment.setCourse(course);
        enrollment.setCompletedAt(LocalDateTime.now());
        return enrollment;
    }

    private CourseRatingEntity ratingOf(int stars) {
        CourseRatingEntity entity = new CourseRatingEntity();
        entity.setCourse(course);
        entity.setUser(student);
        entity.setRating(stars);
        return entity;
    }
}

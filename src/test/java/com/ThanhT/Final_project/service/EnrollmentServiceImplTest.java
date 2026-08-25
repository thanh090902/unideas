package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.response.EnrollmentResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import com.ThanhT.Final_project.enums.CourseStatus;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.EnrollmentMapper;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.service.implementation.EnrollmentServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EnrollmentServiceImplTest {

    @Mock
    CourseRepository courseRepository;
    @Mock
    EnrollmentRepository enrollmentRepository;
    @Mock
    EnrollmentMapper enrollmentMapper;
    @Mock
    CurrentUserProvider currentUserProvider;

    @InjectMocks
    EnrollmentServiceImpl enrollmentService;

    private CourseEntity freeCourse() {
        CourseEntity course = new CourseEntity();
        course.setId(1L);
        course.setUuid(UUID.randomUUID());
        course.setStatus(CourseStatus.PUBLISHED);
        course.setIsFree(true);
        course.setPrice(BigDecimal.ZERO);
        return course;
    }

    private UserEntity student(long id) {
        UserEntity user = new UserEntity();
        user.setId(id);
        return user;
    }

    @Test
    void enrollFree_createsEnrollment_whenCourseIsFreeAndNotYetEnrolled() {
        CourseEntity course = freeCourse();
        UserEntity student = student(5L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(5L, 1L)).thenReturn(false);
        when(enrollmentRepository.save(any(EnrollmentEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(enrollmentMapper.toResponse(any())).thenReturn(
                new EnrollmentResponse(course.getUuid(), "title", null, 0, null));

        EnrollmentResponse response = enrollmentService.enrollFree(course.getUuid());

        assertThat(response.courseUuid()).isEqualTo(course.getUuid());
        verify(enrollmentRepository).save(argThat(e -> e.getUser() == student && e.getCourse() == course));
    }

    @Test
    void enrollFree_throwsCourseNotFree_whenCourseHasPrice() {
        CourseEntity course = freeCourse();
        course.setIsFree(false);
        course.setPrice(new BigDecimal("9.99"));

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));

        assertThatThrownBy(() -> enrollmentService.enrollFree(course.getUuid()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.COURSE_NOT_FREE));

        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    void enrollFree_throwsAlreadyEnrolled_whenEnrollmentExists() {
        CourseEntity course = freeCourse();
        UserEntity student = student(5L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(5L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> enrollmentService.enrollFree(course.getUuid()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.ALREADY_ENROLLED));

        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    void enrollFree_throwsCourseNotFound_whenCourseIsNotPublished() {
        CourseEntity course = freeCourse();
        course.setStatus(CourseStatus.DRAFT);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));

        assertThatThrownBy(() -> enrollmentService.enrollFree(course.getUuid()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.COURSE_NOT_FOUND));
    }
}

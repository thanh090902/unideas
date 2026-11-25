package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseCheerEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mq.cheer.CheerEventProducer;
import com.ThanhT.Final_project.repositories.course.CourseCheerRepository;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.service.implementation.CheerServiceImpl;
import com.ThanhT.Final_project.service.interfaces.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CheerServiceImplTest {

    @Mock
    CourseRepository courseRepository;
    @Mock
    CourseCheerRepository courseCheerRepository;
    @Mock
    EnrollmentRepository enrollmentRepository;
    @Mock
    CurrentUserProvider currentUserProvider;
    @Mock
    NotificationService notificationService;
    @Mock
    CheerEventProducer cheerEventProducer;

    CheerServiceImpl cheerService;

    UUID courseUuid = UUID.randomUUID();
    UserEntity instructor;
    UserEntity student1;
    UserEntity student2;
    CourseEntity course;

    @BeforeEach
    void setUp() {
        cheerService = new CheerServiceImpl(
                courseRepository, courseCheerRepository, enrollmentRepository,
                currentUserProvider, notificationService, cheerEventProducer
        );

        instructor = new UserEntity();
        instructor.setId(1L);
        instructor.setUuid(UUID.randomUUID());
        instructor.setRole(UserRole.INSTRUCTOR);

        student1 = new UserEntity();
        student1.setId(2L);
        student1.setUuid(UUID.randomUUID());
        student1.setRole(UserRole.STUDENT);

        student2 = new UserEntity();
        student2.setId(3L);
        student2.setUuid(UUID.randomUUID());
        student2.setRole(UserRole.STUDENT);

        course = new CourseEntity();
        course.setId(10L);
        course.setUuid(courseUuid);
        course.setInstructor(instructor);
    }

    @Test
    void cheer_notifiesEveryEnrolledStudent_andPublishesMqEvent_whenCallerIsOwningInstructor() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(enrollmentRepository.findByCourse_Id(10L)).thenReturn(List.of(
                enrollment(student1), enrollment(student2)
        ));
        when(courseCheerRepository.save(any(CourseCheerEntity.class))).thenAnswer(invocation -> {
            CourseCheerEntity cheer = invocation.getArgument(0);
            cheer.setId(100L);
            return cheer;
        });

        cheerService.cheer(courseUuid);

        verify(notificationService).notifyCheer(eq(student1), any(CourseCheerEntity.class));
        verify(notificationService).notifyCheer(eq(student2), any(CourseCheerEntity.class));
        verify(cheerEventProducer).publishCheerSent(100L);
    }

    @Test
    void cheer_allowed_whenCallerIsAdmin() {
        UserEntity admin = new UserEntity();
        admin.setId(4L);
        admin.setRole(UserRole.ADMIN);

        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(admin);
        when(enrollmentRepository.findByCourse_Id(10L)).thenReturn(List.of());

        cheerService.cheer(courseUuid);

        verify(courseCheerRepository).save(any(CourseCheerEntity.class));
        verify(cheerEventProducer).publishCheerSent(any());
    }

    @Test
    void cheer_throws_whenCallerIsNotOwningInstructorOrAdmin() {
        UserEntity otherInstructor = new UserEntity();
        otherInstructor.setId(5L);
        otherInstructor.setRole(UserRole.INSTRUCTOR);

        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(otherInstructor);

        assertThatThrownBy(() -> cheerService.cheer(courseUuid))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.CHEER_NOT_ALLOWED);

        verify(courseCheerRepository, never()).save(any());
        verify(cheerEventProducer, never()).publishCheerSent(any());
    }

    @Test
    void cheer_throws_whenCourseNotFound() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cheerService.cheer(courseUuid))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.COURSE_NOT_FOUND);
    }

    private EnrollmentEntity enrollment(UserEntity student) {
        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setUser(student);
        enrollment.setCourse(course);
        return enrollment;
    }
}

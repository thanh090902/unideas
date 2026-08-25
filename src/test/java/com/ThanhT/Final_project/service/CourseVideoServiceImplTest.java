package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.VideoProgressRequest;
import com.ThanhT.Final_project.dto.response.EnrollmentResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.course.CourseVideoEntity;
import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import com.ThanhT.Final_project.entities.enrollment.VideoProgressEntity;
import com.ThanhT.Final_project.enums.UploadStatus;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.CourseVideoMapper;
import com.ThanhT.Final_project.mappers.EnrollmentMapper;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.course.CourseVideoRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.repositories.enrollment.VideoProgressRepository;
import com.ThanhT.Final_project.service.implementation.CourseVideoServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseVideoServiceImplTest {

    @Mock
    CourseRepository courseRepository;
    @Mock
    CourseVideoRepository courseVideoRepository;
    @Mock
    EnrollmentRepository enrollmentRepository;
    @Mock
    VideoProgressRepository videoProgressRepository;
    @Mock
    CourseVideoMapper courseVideoMapper;
    @Mock
    EnrollmentMapper enrollmentMapper;
    @Mock
    CurrentUserProvider currentUserProvider;
    @Mock
    S3Presigner s3Presigner;

    @InjectMocks
    CourseVideoServiceImpl courseVideoService;

    private CourseEntity course(int completionThreshold) {
        CourseEntity course = new CourseEntity();
        course.setId(1L);
        course.setUuid(UUID.randomUUID());
        course.setCompletionThresholdPercent(completionThreshold);
        return course;
    }

    private CourseVideoEntity readyVideo(long id, int durationSeconds) {
        CourseVideoEntity video = new CourseVideoEntity();
        video.setId(id);
        video.setDurationSeconds(durationSeconds);
        video.setUploadStatus(UploadStatus.READY);
        return video;
    }

    @Test
    void recordProgress_throwsNotEnrolled_whenUserHasNoEnrollment() {
        CourseEntity course = course(90);
        UserEntity student = new UserEntity();
        student.setId(5L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(5L, 1L)).thenReturn(Optional.empty());

        VideoProgressRequest request = new VideoProgressRequest(100);

        assertThatThrownBy(() -> courseVideoService.recordProgress(course.getUuid(), 10L, request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.NOT_ENROLLED));
    }

    @Test
    void recordProgress_throwsVideoNotReady_whenUploadStillPending() {
        CourseEntity course = course(90);
        UserEntity student = new UserEntity();
        student.setId(5L);

        CourseVideoEntity pendingVideo = new CourseVideoEntity();
        pendingVideo.setId(10L);
        pendingVideo.setUploadStatus(UploadStatus.PENDING);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(5L, 1L)).thenReturn(Optional.of(enrollment));
        when(courseVideoRepository.findByIdAndCourseId(10L, 1L)).thenReturn(Optional.of(pendingVideo));

        VideoProgressRequest request = new VideoProgressRequest(50);

        assertThatThrownBy(() -> courseVideoService.recordProgress(course.getUuid(), 10L, request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.VIDEO_NOT_READY));
    }

    @Test
    void recordProgress_marksEnrollmentCompleted_whenAllVideosWatchedPastThreshold() {
        CourseEntity course = course(90);
        UserEntity student = new UserEntity();
        student.setId(5L);

        CourseVideoEntity video = readyVideo(10L, 100);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);
        enrollment.setProgressPercent(0);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(5L, 1L)).thenReturn(Optional.of(enrollment));
        when(courseVideoRepository.findByIdAndCourseId(10L, 1L)).thenReturn(Optional.of(video));
        when(videoProgressRepository.findByEnrollmentIdAndVideoId(100L, 10L)).thenReturn(Optional.empty());
        when(videoProgressRepository.save(any(VideoProgressEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseVideoRepository.countByCourseId(1L)).thenReturn(1);

        VideoProgressEntity completedProgress = new VideoProgressEntity();
        completedProgress.setCompleted(true);
        when(videoProgressRepository.findByEnrollmentId(100L)).thenReturn(List.of(completedProgress));

        when(enrollmentRepository.save(any(EnrollmentEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(enrollmentMapper.toResponse(enrollment)).thenReturn(
                new EnrollmentResponse(course.getUuid(), "title", null, 100, null));

        VideoProgressRequest request = new VideoProgressRequest(95); // >= 90% cua 100s

        EnrollmentResponse response = courseVideoService.recordProgress(course.getUuid(), 10L, request);

        assertThat(response.progressPercent()).isEqualTo(100);
        assertThat(enrollment.getProgressPercent()).isEqualTo(100);
        assertThat(enrollment.getCompletedAt()).isNotNull();
    }

    @Test
    void recordProgress_neverRegressesWatchedSeconds_whenNewValueIsLower() {
        CourseEntity course = course(90);
        UserEntity student = new UserEntity();
        student.setId(5L);

        CourseVideoEntity video = readyVideo(10L, 200);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        VideoProgressEntity existingProgress = new VideoProgressEntity();
        existingProgress.setWatchedSeconds(150);
        existingProgress.setCompleted(false);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(5L, 1L)).thenReturn(Optional.of(enrollment));
        when(courseVideoRepository.findByIdAndCourseId(10L, 1L)).thenReturn(Optional.of(video));
        when(videoProgressRepository.findByEnrollmentIdAndVideoId(100L, 10L)).thenReturn(Optional.of(existingProgress));
        when(videoProgressRepository.save(any(VideoProgressEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseVideoRepository.countByCourseId(1L)).thenReturn(1);
        when(videoProgressRepository.findByEnrollmentId(100L)).thenReturn(List.of(existingProgress));
        when(enrollmentRepository.save(any(EnrollmentEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(enrollmentMapper.toResponse(enrollment)).thenReturn(
                new EnrollmentResponse(course.getUuid(), "title", null, 0, null));

        VideoProgressRequest request = new VideoProgressRequest(50); // thap hon 150 da xem truoc do

        courseVideoService.recordProgress(course.getUuid(), 10L, request);

        assertThat(existingProgress.getWatchedSeconds()).isEqualTo(150);
    }
}

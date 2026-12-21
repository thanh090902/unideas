package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.VideoProgressRequest;
import com.ThanhT.Final_project.dto.request.VideoUpdateRequest;
import com.ThanhT.Final_project.dto.response.CourseVideoResponse;
import com.ThanhT.Final_project.dto.response.EnrollmentResponse;
import com.ThanhT.Final_project.entities.assessment.LectureQuizEntity;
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
import com.ThanhT.Final_project.repositories.assessment.LectureQuizRepository;
import com.ThanhT.Final_project.repositories.assessment.QuizAttemptRepository;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.course.CourseVideoRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.repositories.enrollment.VideoProgressRepository;
import com.ThanhT.Final_project.service.implementation.CourseVideoServiceImpl;
import com.ThanhT.Final_project.service.interfaces.CertificateService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
    LectureQuizRepository lectureQuizRepository;
    @Mock
    QuizAttemptRepository quizAttemptRepository;
    @Mock
    CourseVideoMapper courseVideoMapper;
    @Mock
    EnrollmentMapper enrollmentMapper;
    @Mock
    CurrentUserProvider currentUserProvider;
    @Mock
    S3Presigner s3Presigner;
    @Mock
    CertificateService certificateService;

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
        enrollment.setUser(student);
        enrollment.setProgressPercent(0);

        // Da xem 80/100s that su cach day 30s (khong phai lan bao cao dau tien) - bao cao tiep
        // theo len 95s la hop ly (toi da cho phep ~30*2+10=70s tang them).
        VideoProgressEntity existingProgress = new VideoProgressEntity();
        existingProgress.setWatchedSeconds(80);
        existingProgress.setCompleted(false);
        existingProgress.setLastReportedAt(LocalDateTime.now().minusSeconds(30));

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
                new EnrollmentResponse(course.getUuid(), "title", null, 100, null));

        VideoProgressRequest request = new VideoProgressRequest(95); // >= 90% cua 100s

        EnrollmentResponse response = courseVideoService.recordProgress(course.getUuid(), 10L, request);

        assertThat(existingProgress.getWatchedSeconds()).isEqualTo(95);
        assertThat(response.progressPercent()).isEqualTo(100);
        assertThat(enrollment.getProgressPercent()).isEqualTo(100);
        assertThat(enrollment.getCompletedAt()).isNotNull();
    }

    @Test
    void recordProgress_clampsFirstEverReport_preventingInstantCompletionBySeeking() {
        CourseEntity course = course(90);
        UserEntity student = new UserEntity();
        student.setId(5L);

        CourseVideoEntity video = readyVideo(10L, 100);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(5L, 1L)).thenReturn(Optional.of(enrollment));
        when(courseVideoRepository.findByIdAndCourseId(10L, 1L)).thenReturn(Optional.of(video));
        when(videoProgressRepository.findByEnrollmentIdAndVideoId(100L, 10L)).thenReturn(Optional.empty());
        when(videoProgressRepository.save(any(VideoProgressEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseVideoRepository.countByCourseId(1L)).thenReturn(1);

        ArgumentCaptor<VideoProgressEntity> captor = ArgumentCaptor.forClass(VideoProgressEntity.class);

        when(videoProgressRepository.findByEnrollmentId(100L)).thenAnswer(inv -> List.of());
        when(enrollmentRepository.save(any(EnrollmentEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(enrollmentMapper.toResponse(enrollment)).thenReturn(
                new EnrollmentResponse(course.getUuid(), "title", null, 0, null));

        // Seek ngay tu dau len gan cuoi video (95/100s) trong lan bao cao DAU TIEN - day chinh la
        // kich ban bug bao cao: tua 1 doan la nhay thang len 100% ma khong xem thuc su.
        VideoProgressRequest request = new VideoProgressRequest(95);

        courseVideoService.recordProgress(course.getUuid(), 10L, request);

        verify(videoProgressRepository).save(captor.capture());
        VideoProgressEntity saved = captor.getValue();

        assertThat(saved.getWatchedSeconds()).isLessThanOrEqualTo(15);
        assertThat(saved.getCompleted()).isFalse();
        assertThat(enrollment.getCompletedAt()).isNull();
    }

    @Test
    void recordProgress_rejectsImplausibleForwardJump_whenSeekingAheadOfElapsedTime() {
        CourseEntity course = course(90);
        UserEntity student = new UserEntity();
        student.setId(5L);

        CourseVideoEntity video = readyVideo(10L, 100);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        // Da xem 10s, lan bao cao truoc chi cach day 2s that su - khong the nao da xem them 85s.
        VideoProgressEntity existingProgress = new VideoProgressEntity();
        existingProgress.setWatchedSeconds(10);
        existingProgress.setCompleted(false);
        existingProgress.setLastReportedAt(LocalDateTime.now().minusSeconds(2));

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

        VideoProgressRequest request = new VideoProgressRequest(95); // tua toi gan cuoi

        courseVideoService.recordProgress(course.getUuid(), 10L, request);

        // Toi da duoc chap nhan: 10 (cu) + 2*2 (he so x2) + min(10,2) (grace gioi han theo elapsed) = 16s
        // - con xa 90% cua 100s. Nguong assert van la 24 (long hon muc that su) de khong phu thuoc chi tiet
        // cong thuc, chi can dam bao van bi gioi han hop ly.
        assertThat(existingProgress.getWatchedSeconds()).isLessThanOrEqualTo(24);
        assertThat(existingProgress.getCompleted()).isFalse();
        assertThat(enrollment.getCompletedAt()).isNull();
    }

    @Test
    void recordProgress_spamReports_cannotStackGraceSeconds() {
        CourseEntity course = course(90);
        UserEntity student = new UserEntity();
        student.setId(5L);

        CourseVideoEntity video = readyVideo(10L, 754);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        // Da xem 15s (vua clamp lan bao cao dau), lan bao cao truoc la ngay "bay gio" - mo phong
        // client spam POST progress lien tiep voi elapsed ~ 0s moi lan.
        VideoProgressEntity existingProgress = new VideoProgressEntity();
        existingProgress.setWatchedSeconds(15);
        existingProgress.setCompleted(false);
        existingProgress.setLastReportedAt(LocalDateTime.now());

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

        VideoProgressRequest request = new VideoProgressRequest(754); // luon bao "da xem het"

        for (int i = 0; i < 80; i++) {
            courseVideoService.recordProgress(course.getUuid(), 10L, request);
        }

        // Khong con cong don grace moi request nua - du 80 request lien tiep, watchedSeconds van
        // phai gan voi muc ban dau (nguong long de khong phu thuoc do tre thuc te cua may chay test).
        assertThat(existingProgress.getWatchedSeconds()).isLessThanOrEqualTo(20);
        assertThat(existingProgress.getCompleted()).isFalse();
    }

    @Test
    void recordProgress_normalCadence_acceptsFullProgress_at1x() {
        CourseEntity course = course(90);
        UserEntity student = new UserEntity();
        student.setId(5L);

        CourseVideoEntity video = readyVideo(10L, 1000);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        // Xem that o toc do 1x: 8s video trong dung 8s thuc - phai duoc chap nhan day du, khong bi cat.
        VideoProgressEntity existingProgress = new VideoProgressEntity();
        existingProgress.setWatchedSeconds(16);
        existingProgress.setCompleted(false);
        existingProgress.setLastReportedAt(LocalDateTime.now().minusSeconds(8));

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

        VideoProgressRequest request = new VideoProgressRequest(24);

        courseVideoService.recordProgress(course.getUuid(), 10L, request);

        assertThat(existingProgress.getWatchedSeconds()).isEqualTo(24);
    }

    @Test
    void recordProgress_normalCadence_acceptsFullProgress_at2x() {
        CourseEntity course = course(90);
        UserEntity student = new UserEntity();
        student.setId(5L);

        CourseVideoEntity video = readyVideo(10L, 1000);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        // Xem that o toc do 2x: 8s noi dung video trong 4s thuc - van phai duoc chap nhan day du
        // nho PLAYBACK_ALLOWANCE_MULTIPLIER, khong bi cat chi vi gioi han grace theo elapsed.
        VideoProgressEntity existingProgress = new VideoProgressEntity();
        existingProgress.setWatchedSeconds(16);
        existingProgress.setCompleted(false);
        existingProgress.setLastReportedAt(LocalDateTime.now().minusSeconds(4));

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

        VideoProgressRequest request = new VideoProgressRequest(24);

        courseVideoService.recordProgress(course.getUuid(), 10L, request);

        assertThat(existingProgress.getWatchedSeconds()).isEqualTo(24);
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

    @Test
    void recordProgress_throwsVideoLocked_whenAnEarlierVideoHasUnattemptedQuiz() {
        CourseEntity course = course(90);
        UserEntity student = new UserEntity();
        student.setId(5L);

        CourseVideoEntity video1 = readyVideo(10L, 100);
        video1.setOrderIndex(0);
        CourseVideoEntity video2 = readyVideo(11L, 100);
        video2.setOrderIndex(1);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        LectureQuizEntity quiz = new LectureQuizEntity();
        quiz.setId(50L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(5L, 1L)).thenReturn(Optional.of(enrollment));
        when(courseVideoRepository.findByIdAndCourseId(11L, 1L)).thenReturn(Optional.of(video2));
        when(courseVideoRepository.findByCourseIdOrderByOrderIndexAsc(1L)).thenReturn(List.of(video1, video2));
        when(lectureQuizRepository.findByVideoId(10L)).thenReturn(Optional.of(quiz));
        when(quizAttemptRepository.existsByQuiz_IdAndUser_Id(50L, 5L)).thenReturn(false);

        VideoProgressRequest request = new VideoProgressRequest(10);

        assertThatThrownBy(() -> courseVideoService.recordProgress(course.getUuid(), 11L, request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.VIDEO_LOCKED));
    }

    @Test
    void listForViewing_locksVideosAfterOneWithUnattemptedQuiz() throws Exception {
        UserEntity instructor = new UserEntity();
        instructor.setId(1L);

        CourseEntity course = course(90);
        course.setInstructor(instructor);

        UserEntity student = new UserEntity();
        student.setId(5L);

        CourseVideoEntity video1 = readyVideo(10L, 100);
        video1.setOrderIndex(0);
        CourseVideoEntity video2 = readyVideo(11L, 100);
        video2.setOrderIndex(1);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        LectureQuizEntity quiz = new LectureQuizEntity();
        quiz.setId(50L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(5L, 1L)).thenReturn(true);
        when(enrollmentRepository.findByUserIdAndCourseId(5L, 1L)).thenReturn(Optional.of(enrollment));
        when(courseVideoRepository.findByCourseIdOrderByOrderIndexAsc(1L)).thenReturn(List.of(video1, video2));
        when(videoProgressRepository.findByEnrollmentIdAndVideoId(eq(100L), any())).thenReturn(Optional.empty());
        when(lectureQuizRepository.findByVideoId(10L)).thenReturn(Optional.of(quiz));
        when(lectureQuizRepository.findByVideoId(11L)).thenReturn(Optional.empty());
        when(quizAttemptRepository.existsByQuiz_IdAndUser_Id(50L, 5L)).thenReturn(false);

        software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest presignedGet =
                mock(software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest.class);
        when(presignedGet.url()).thenReturn(new java.net.URL("https://example.com/video"));
        when(s3Presigner.presignGetObject(any(software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest.class)))
                .thenReturn(presignedGet);

        when(courseVideoMapper.toResponse(any(CourseVideoEntity.class), any(), any(), any()))
                .thenAnswer(inv -> new CourseVideoResponse(
                        ((CourseVideoEntity) inv.getArgument(0)).getId(), "t", 100, 0, UploadStatus.READY,
                        inv.getArgument(1), null, null, null, inv.getArgument(3)
                ));

        List<CourseVideoResponse> responses = courseVideoService.listForViewing(course.getUuid());

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).locked()).isFalse();
        assertThat(responses.get(1).locked()).isTrue();
        assertThat(responses.get(1).playbackUrl()).isNull();
    }

    @Test
    void updateVideo_updatesTitle_whenOwnerCalls() {
        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        CourseEntity course = course(90);
        course.setInstructor(instructor);
        CourseVideoEntity video = readyVideo(10L, 100);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(courseVideoRepository.findByIdAndCourseId(10L, 1L)).thenReturn(Optional.of(video));
        when(courseVideoRepository.save(any(CourseVideoEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseVideoMapper.toResponse(video, null)).thenReturn(
                new CourseVideoResponse(10L, "New title", 100, 0, UploadStatus.READY, null, null, null, null, null));

        CourseVideoResponse response = courseVideoService.updateVideo(course.getUuid(), 10L, new VideoUpdateRequest("New title"));

        assertThat(video.getTitle()).isEqualTo("New title");
        assertThat(response.title()).isEqualTo("New title");
    }

    @Test
    void updateVideo_throwsCourseNotOwner_whenCallerIsNotInstructor() {
        UserEntity owner = new UserEntity();
        owner.setId(1L);
        CourseEntity course = course(90);
        course.setInstructor(owner);

        UserEntity other = new UserEntity();
        other.setId(2L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(other);

        assertThatThrownBy(() -> courseVideoService.updateVideo(course.getUuid(), 10L, new VideoUpdateRequest("Hacked title")))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.COURSE_NOT_OWNER));
    }

    @Test
    void deleteVideo_cascadesQuizAndProgress_thenDeletesTheVideo() {
        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        CourseEntity course = course(90);
        course.setInstructor(instructor);
        CourseVideoEntity video = readyVideo(10L, 100);

        LectureQuizEntity quiz = new LectureQuizEntity();
        quiz.setId(50L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(courseVideoRepository.findByIdAndCourseId(10L, 1L)).thenReturn(Optional.of(video));
        when(lectureQuizRepository.findByVideoId(10L)).thenReturn(Optional.of(quiz));

        courseVideoService.deleteVideo(course.getUuid(), 10L);

        verify(quizAttemptRepository).deleteByQuiz_Id(50L);
        verify(lectureQuizRepository).delete(quiz);
        verify(videoProgressRepository).deleteByVideoId(10L);
        verify(courseVideoRepository).delete(video);
    }

    @Test
    void deleteVideo_skipsQuizCleanup_whenVideoHasNoQuiz() {
        UserEntity instructor = new UserEntity();
        instructor.setId(1L);
        CourseEntity course = course(90);
        course.setInstructor(instructor);
        CourseVideoEntity video = readyVideo(10L, 100);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(courseVideoRepository.findByIdAndCourseId(10L, 1L)).thenReturn(Optional.of(video));
        when(lectureQuizRepository.findByVideoId(10L)).thenReturn(Optional.empty());

        courseVideoService.deleteVideo(course.getUuid(), 10L);

        verify(quizAttemptRepository, never()).deleteByQuiz_Id(any());
        verify(lectureQuizRepository, never()).delete(any(LectureQuizEntity.class));
        verify(videoProgressRepository).deleteByVideoId(10L);
        verify(courseVideoRepository).delete(video);
    }

    @Test
    void recordProgress_acceptsRawWatchedSeconds_whenCourseStrictProgressDisabled() {
        CourseEntity course = course(90);
        course.setStrictProgressEnabled(false);
        UserEntity student = new UserEntity();
        student.setId(5L);

        CourseVideoEntity video = readyVideo(10L, 100);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(5L, 1L)).thenReturn(Optional.of(enrollment));
        when(courseVideoRepository.findByIdAndCourseId(10L, 1L)).thenReturn(Optional.of(video));
        when(videoProgressRepository.findByEnrollmentIdAndVideoId(100L, 10L)).thenReturn(Optional.empty());
        when(videoProgressRepository.save(any(VideoProgressEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseVideoRepository.countByCourseId(1L)).thenReturn(1);
        when(videoProgressRepository.findByEnrollmentId(100L)).thenReturn(List.of());
        when(enrollmentRepository.save(any(EnrollmentEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(enrollmentMapper.toResponse(enrollment)).thenReturn(
                new EnrollmentResponse(course.getUuid(), "title", null, 100, null));

        // Bao cao ngay 95/100s trong lan bao cao DAU TIEN - se bi chan neu strict, nhung khoa hoc
        // nay da tat strict progress nen phai duoc chap nhan nguyen gia tri.
        VideoProgressRequest request = new VideoProgressRequest(95);

        courseVideoService.recordProgress(course.getUuid(), 10L, request);

        ArgumentCaptor<VideoProgressEntity> captor = ArgumentCaptor.forClass(VideoProgressEntity.class);
        verify(videoProgressRepository).save(captor.capture());
        assertThat(captor.getValue().getWatchedSeconds()).isEqualTo(95);
        // KHONG duoc luu firstPassCompleted=true chi vi course dang tat strict - neu luu, giang vien
        // bat lai strict sau nay se khong the khoa lai video nay (day chinh la bug da tim thay va sua).
        assertThat(captor.getValue().getFirstPassCompleted()).isFalse();
    }

    @Test
    void recordProgress_reLocksNextTime_whenStrictProgressReEnabledAfterBeingDisabled() {
        CourseEntity course = course(90);
        course.setStrictProgressEnabled(false);
        UserEntity student = new UserEntity();
        student.setId(5L);

        CourseVideoEntity video = readyVideo(10L, 100);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        VideoProgressEntity progress = new VideoProgressEntity();
        progress.setWatchedSeconds(0);
        progress.setFirstPassCompleted(false);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(5L, 1L)).thenReturn(Optional.of(enrollment));
        when(courseVideoRepository.findByIdAndCourseId(10L, 1L)).thenReturn(Optional.of(video));
        when(videoProgressRepository.findByEnrollmentIdAndVideoId(100L, 10L)).thenReturn(Optional.of(progress));
        when(videoProgressRepository.save(any(VideoProgressEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseVideoRepository.countByCourseId(1L)).thenReturn(1);
        when(videoProgressRepository.findByEnrollmentId(100L)).thenReturn(List.of(progress));
        when(enrollmentRepository.save(any(EnrollmentEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(enrollmentMapper.toResponse(enrollment)).thenReturn(
                new EnrollmentResponse(course.getUuid(), "title", null, 0, null));

        // Buoc 1: hoc vien xem mot chut trong luc course dang TAT strict.
        courseVideoService.recordProgress(course.getUuid(), 10L, new VideoProgressRequest(30));
        assertThat(progress.getFirstPassCompleted()).isFalse();

        // Buoc 2: giang vien BAT LAI strict. Bao cao tiep theo (chua dat 98%) khong duoc mo khoa -
        // truoc khi sua, buoc 1 da lam hong du lieu khien video nay "vinh vien" mo khoa du sau do
        // co bat lai strict hay khong.
        course.setStrictProgressEnabled(true);
        courseVideoService.recordProgress(course.getUuid(), 10L, new VideoProgressRequest(40));
        assertThat(progress.getFirstPassCompleted()).isFalse();
    }

    @Test
    void recordProgress_neverThrowsVideoLocked_whenCourseStrictProgressDisabled() {
        CourseEntity course = course(90);
        course.setStrictProgressEnabled(false);
        UserEntity student = new UserEntity();
        student.setId(5L);

        CourseVideoEntity video1 = readyVideo(10L, 100);
        video1.setOrderIndex(0);
        CourseVideoEntity video2 = readyVideo(11L, 100);
        video2.setOrderIndex(1);

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setId(100L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.findByUserIdAndCourseId(5L, 1L)).thenReturn(Optional.of(enrollment));
        when(courseVideoRepository.findByIdAndCourseId(11L, 1L)).thenReturn(Optional.of(video2));
        when(videoProgressRepository.findByEnrollmentIdAndVideoId(100L, 11L)).thenReturn(Optional.empty());
        when(videoProgressRepository.save(any(VideoProgressEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseVideoRepository.countByCourseId(1L)).thenReturn(2);
        when(videoProgressRepository.findByEnrollmentId(100L)).thenReturn(List.of());
        when(enrollmentRepository.save(any(EnrollmentEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(enrollmentMapper.toResponse(enrollment)).thenReturn(
                new EnrollmentResponse(course.getUuid(), "title", null, 0, null));

        VideoProgressRequest request = new VideoProgressRequest(5);

        // video1 co quiz chua lam se khong bao gio duoc kiem tra vi isVideoLocked bi bo qua hoan
        // toan khi khoa hoc tat strict progress - khong stub lectureQuizRepository/quizAttemptRepository
        // o day de chung minh dieu do (goi toi se nem NPE/UnnecessaryStubbing neu code con doi hoi).
        courseVideoService.recordProgress(course.getUuid(), 11L, request);

        verifyNoInteractions(lectureQuizRepository, quizAttemptRepository);
    }
}

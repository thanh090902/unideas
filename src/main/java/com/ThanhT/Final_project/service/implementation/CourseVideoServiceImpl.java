package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.VideoCompleteRequest;
import com.ThanhT.Final_project.dto.request.VideoPresignRequest;
import com.ThanhT.Final_project.dto.request.VideoProgressRequest;
import com.ThanhT.Final_project.dto.response.CourseVideoResponse;
import com.ThanhT.Final_project.dto.response.EnrollmentResponse;
import com.ThanhT.Final_project.dto.response.VideoPresignResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.course.CourseVideoEntity;
import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import com.ThanhT.Final_project.entities.enrollment.VideoProgressEntity;
import com.ThanhT.Final_project.enums.UploadStatus;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.CourseVideoMapper;
import com.ThanhT.Final_project.mappers.EnrollmentMapper;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.course.CourseVideoRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.repositories.enrollment.VideoProgressRepository;
import com.ThanhT.Final_project.service.interfaces.CourseVideoService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CourseVideoServiceImpl implements CourseVideoService {

    CourseRepository courseRepository;
    CourseVideoRepository courseVideoRepository;
    EnrollmentRepository enrollmentRepository;
    VideoProgressRepository videoProgressRepository;
    CourseVideoMapper courseVideoMapper;
    EnrollmentMapper enrollmentMapper;
    CurrentUserProvider currentUserProvider;
    S3Presigner s3Presigner;

    // @NonFinal - day la config value bang @Value, khong phai dependency constructor-inject nhu cac field o tren.
    @NonFinal
    @Value("${app.aws.s3.bucket}")
    String bucket;

    @NonFinal
    @Value("${app.aws.s3.presign-put-ttl-minutes}")
    long presignPutTtlMinutes;

    @NonFinal
    @Value("${app.aws.s3.presign-get-ttl-minutes}")
    long presignGetTtlMinutes;

    // ================= REQUEST UPLOAD (presign PUT) =================
    @Override
    @Transactional
    public VideoPresignResponse requestUpload(UUID courseUuid, VideoPresignRequest request) {

        CourseEntity course = requireOwnedCourse(courseUuid);

        CourseVideoEntity video = new CourseVideoEntity();
        video.setCourse(course);
        video.setTitle(request.title());
        video.setOrderIndex(courseVideoRepository.countByCourseId(course.getId()));
        video.setUploadStatus(UploadStatus.PENDING);
        video = courseVideoRepository.save(video);

        String key = "courses/%s/videos/%d".formatted(course.getUuid(), video.getId());
        video.setS3Key(key);
        courseVideoRepository.save(video);

        String presignedPutUrl = presignPut(key);

        return new VideoPresignResponse(video.getId(), presignedPutUrl);
    }

    // ================= COMPLETE UPLOAD =================
    @Override
    @Transactional
    public CourseVideoResponse completeUpload(UUID courseUuid, Long videoId, VideoCompleteRequest request) {

        CourseEntity course = requireOwnedCourse(courseUuid);
        CourseVideoEntity video = requireVideo(course, videoId);

        video.setDurationSeconds(request.durationSeconds());
        video.setUploadStatus(UploadStatus.READY);

        return courseVideoMapper.toResponse(courseVideoRepository.save(video), null);
    }

    // ================= LIST FOR VIEWING (presign GET) =================
    @Override
    public List<CourseVideoResponse> listForViewing(UUID courseUuid) {

        CourseEntity course = findCourse(courseUuid);
        requireEnrolledOrOwner(course);

        return courseVideoRepository.findByCourseIdOrderByOrderIndexAsc(course.getId()).stream()
                .map(video -> courseVideoMapper.toResponse(
                        video,
                        video.getUploadStatus() == UploadStatus.READY ? presignGet(video.getS3Key()) : null
                ))
                .toList();
    }

    // ================= PROGRESS =================
    @Override
    @Transactional
    public EnrollmentResponse recordProgress(UUID courseUuid, Long videoId, VideoProgressRequest request) {

        CourseEntity course = findCourse(courseUuid);
        UserEntity currentUser = currentUserProvider.getCurrentUser();

        EnrollmentEntity enrollment = enrollmentRepository.findByUserIdAndCourseId(currentUser.getId(), course.getId())
                .orElseThrow(() -> new AppException(ErrorCode.NOT_ENROLLED));

        CourseVideoEntity video = requireVideo(course, videoId);

        if (video.getUploadStatus() != UploadStatus.READY) {
            throw new AppException(ErrorCode.VIDEO_NOT_READY);
        }

        VideoProgressEntity progress = videoProgressRepository.findByEnrollmentIdAndVideoId(enrollment.getId(), video.getId())
                .orElseGet(() -> {
                    VideoProgressEntity created = new VideoProgressEntity();
                    created.setEnrollment(enrollment);
                    created.setVideo(video);
                    return created;
                });

        // Khong cho lui tien do neu client gui watchedSeconds nho hon lan truoc.
        int watchedSeconds = Math.max(progress.getWatchedSeconds(), request.watchedSeconds());
        progress.setWatchedSeconds(watchedSeconds);

        boolean completed = video.getDurationSeconds() != null
                && watchedSeconds >= video.getDurationSeconds() * 0.9;
        progress.setCompleted(completed);

        videoProgressRepository.save(progress);

        recalculateEnrollmentProgress(enrollment, course);

        return enrollmentMapper.toResponse(enrollment);
    }

    // ================= HELPER =================

    private void recalculateEnrollmentProgress(EnrollmentEntity enrollment, CourseEntity course) {

        int totalVideos = courseVideoRepository.countByCourseId(course.getId());
        long completedVideos = videoProgressRepository.findByEnrollmentId(enrollment.getId()).stream()
                .filter(VideoProgressEntity::getCompleted)
                .count();

        int progressPercent = totalVideos == 0 ? 0 : (int) Math.round(completedVideos * 100.0 / totalVideos);
        enrollment.setProgressPercent(progressPercent);

        // Cap chung chi (Module 04, tuan 2) se duoc trigger tu day khi CertificateService ton tai.
        if (enrollment.getCompletedAt() == null && progressPercent >= course.getCompletionThresholdPercent()) {
            enrollment.setCompletedAt(LocalDateTime.now());
        }

        enrollmentRepository.save(enrollment);
    }

    private CourseEntity findCourse(UUID courseUuid) {
        return courseRepository.findByUuid(courseUuid)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
    }

    private CourseEntity requireOwnedCourse(UUID courseUuid) {

        CourseEntity course = findCourse(courseUuid);
        UserEntity currentUser = currentUserProvider.getCurrentUser();

        if (!course.getInstructor().getId().equals(currentUser.getId()) && currentUser.getRole() != UserRole.ADMIN) {
            throw new AppException(ErrorCode.COURSE_NOT_OWNER);
        }

        return course;
    }

    private void requireEnrolledOrOwner(CourseEntity course) {

        UserEntity currentUser = currentUserProvider.getCurrentUser();

        boolean ownerOrAdmin = course.getInstructor().getId().equals(currentUser.getId())
                || currentUser.getRole() == UserRole.ADMIN;

        if (ownerOrAdmin) return;

        if (!enrollmentRepository.existsByUserIdAndCourseId(currentUser.getId(), course.getId())) {
            throw new AppException(ErrorCode.NOT_ENROLLED);
        }
    }

    private CourseVideoEntity requireVideo(CourseEntity course, Long videoId) {
        return courseVideoRepository.findByIdAndCourseId(videoId, course.getId())
                .orElseThrow(() -> new AppException(ErrorCode.VIDEO_NOT_FOUND));
    }

    private String presignPut(String key) {
        PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(presignPutTtlMinutes))
                .putObjectRequest(PutObjectRequest.builder().bucket(bucket).key(key).build())
                .build();

        return s3Presigner.presignPutObject(presignRequest).url().toString();
    }

    private String presignGet(String key) {
        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(presignGetTtlMinutes))
                .getObjectRequest(GetObjectRequest.builder().bucket(bucket).key(key).build())
                .build();

        return s3Presigner.presignGetObject(presignRequest).url().toString();
    }
}

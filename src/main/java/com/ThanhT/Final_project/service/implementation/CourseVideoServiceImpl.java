package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.VideoCompleteRequest;
import com.ThanhT.Final_project.dto.request.VideoPresignRequest;
import com.ThanhT.Final_project.dto.request.VideoProgressRequest;
import com.ThanhT.Final_project.dto.request.VideoUpdateRequest;
import com.ThanhT.Final_project.dto.response.CourseVideoResponse;
import com.ThanhT.Final_project.dto.response.EnrollmentResponse;
import com.ThanhT.Final_project.dto.response.VideoPresignResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.course.CourseVideoEntity;
import com.ThanhT.Final_project.entities.assessment.LectureQuizEntity;
import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import com.ThanhT.Final_project.entities.enrollment.VideoProgressEntity;
import com.ThanhT.Final_project.enums.UploadStatus;
import com.ThanhT.Final_project.enums.UserRole;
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
import com.ThanhT.Final_project.service.interfaces.CertificateService;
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
import java.util.ArrayList;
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
    LectureQuizRepository lectureQuizRepository;
    QuizAttemptRepository quizAttemptRepository;
    CourseVideoMapper courseVideoMapper;
    EnrollmentMapper enrollmentMapper;
    CurrentUserProvider currentUserProvider;
    S3Presigner s3Presigner;
    CertificateService certificateService;

    // Prevents faking progress by seeking the video instead of actually watching it:
    // - The FIRST report for a video is only accepted up to this many seconds (the frontend reports
    //   every 8s of actual watch time - see REPORT_INTERVAL_SECONDS in learn/[uuid]/page.tsx - so a
    //   first report much larger than this can only come from seeking right after opening the video).
    // - From the 2nd report onward, watched_seconds can only increase by at most the real elapsed time
    //   (multiplied by an allowance factor for 2x playback speed, plus a safety margin for network
    //   latency/throttled tabs) - this blocks seeking a large chunk within a short reporting interval.
    private static final int FIRST_REPORT_MAX_SECONDS = 15;
    private static final double PLAYBACK_ALLOWANCE_MULTIPLIER = 2.0;
    private static final int REPORT_GRACE_SECONDS = 10;

    // @NonFinal - this is a config value injected via @Value, not a constructor-injected dependency like the fields above.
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

    // ================= UPDATE (edit title) =================
    @Override
    @Transactional
    public CourseVideoResponse updateVideo(UUID courseUuid, Long videoId, VideoUpdateRequest request) {

        CourseEntity course = requireOwnedCourse(courseUuid);
        CourseVideoEntity video = requireVideo(course, videoId);

        video.setTitle(request.title());

        return courseVideoMapper.toResponse(courseVideoRepository.save(video), null);
    }

    // ================= DELETE =================
    @Override
    @Transactional
    public void deleteVideo(UUID courseUuid, Long videoId) {

        CourseEntity course = requireOwnedCourse(courseUuid);
        CourseVideoEntity video = requireVideo(course, videoId);

        // Delete in the correct FK order: quiz_attempts -> lecture_quizzes (cascades to delete
        // questions via orphanRemoval) -> video_progress -> the video itself. Does not delete the
        // object on S3 (out of scope for this service, which only holds an S3Presigner with no delete
        // permission) - an orphaned object on S3 is an acceptable trade-off that doesn't affect the
        // correctness of the application's data.
        lectureQuizRepository.findByVideoId(video.getId()).ifPresent(quiz -> {
            quizAttemptRepository.deleteByQuiz_Id(quiz.getId());
            lectureQuizRepository.delete(quiz);
        });
        videoProgressRepository.deleteByVideoId(video.getId());
        courseVideoRepository.delete(video);
    }

    // ================= LIST FOR VIEWING (presign GET) =================
    @Override
    public List<CourseVideoResponse> listForViewing(UUID courseUuid) {

        CourseEntity course = findCourse(courseUuid);
        requireEnrolledOrOwner(course);

        UserEntity currentUser = currentUserProvider.getCurrentUser();
        Long enrollmentId = enrollmentRepository.findByUserIdAndCourseId(currentUser.getId(), course.getId())
                .map(EnrollmentEntity::getId)
                .orElse(null); // null when the owner/admin is previewing without being enrolled

        List<CourseVideoEntity> orderedVideos = courseVideoRepository.findByCourseIdOrderByOrderIndexAsc(course.getId());

        // Sequential lock: once a video with a quiz the student hasn't taken is encountered, every
        // video AFTER it is locked until that quiz is taken - see the detailed explanation in
        // isQuizPending() (Module 08).
        boolean locked = false;
        List<CourseVideoResponse> result = new ArrayList<>();

        for (CourseVideoEntity video : orderedVideos) {
            boolean isLockedForThisVideo = enrollmentId != null && locked;

            String playbackUrl = !isLockedForThisVideo && video.getUploadStatus() == UploadStatus.READY
                    ? presignGet(video.getS3Key())
                    : null;
            VideoProgressEntity progress = enrollmentId != null
                    ? videoProgressRepository.findByEnrollmentIdAndVideoId(enrollmentId, video.getId()).orElse(null)
                    : null;

            result.add(courseVideoMapper.toResponse(
                    video, playbackUrl, progress, enrollmentId != null ? isLockedForThisVideo : null
            ));

            if (enrollmentId != null && course.getStrictProgressEnabled() && isQuizPending(video, currentUser)) {
                locked = true;
            }
        }

        return result;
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

        boolean strict = course.getStrictProgressEnabled();

        if (strict && isVideoLocked(course, video, currentUser)) {
            throw new AppException(ErrorCode.VIDEO_LOCKED);
        }

        VideoProgressEntity progress = videoProgressRepository.findByEnrollmentIdAndVideoId(enrollment.getId(), video.getId())
                .orElseGet(() -> {
                    VideoProgressEntity created = new VideoProgressEntity();
                    created.setEnrollment(enrollment);
                    created.setVideo(video);
                    return created;
                });

        // Course with strict mode off: no rate limit on reporting, only keep the never-decrease-progress
        // rule (Math.max) since that's ordinary data hygiene, unrelated to strictness level.
        int watchedSeconds = strict
                ? boundWatchedSeconds(progress, request.watchedSeconds())
                : Math.max(progress.getWatchedSeconds(), request.watchedSeconds());
        progress.setWatchedSeconds(watchedSeconds);
        progress.setLastReportedAt(LocalDateTime.now());

        boolean completed = video.getDurationSeconds() != null
                && watchedSeconds >= video.getDurationSeconds() * 0.9;
        progress.setCompleted(completed);

        // firstPassCompleted is one-directional (never reset back to false) - it permanently unlocks
        // free seeking once the learner has watched through continuously for the first time, using the
        // already properly clamped watchedSeconds from boundWatchedSeconds() as proof of "genuine
        // viewing" (see Module 08).
        //
        // IMPORTANT: only set it true while actually IN STRICT MODE and the threshold is genuinely met -
        // never "preemptively" set it true just because the course currently has strict mode off, because
        // this flag is one-directional (it can't be reset). If we did, a learner who watched a portion
        // while the course had strict mode off would stay PERMANENTLY unlocked even after the instructor
        // RE-ENABLES strict progress - defeating the instructor's intent. The "unlocked because the course
        // isn't strict" state must always be computed DYNAMICALLY (done on the frontend/backend caller
        // side: !strict || firstPassCompleted), never BAKED into this flag.
        if (strict && !progress.getFirstPassCompleted()
                && video.getDurationSeconds() != null && watchedSeconds >= video.getDurationSeconds() * 0.98) {
            progress.setFirstPassCompleted(true);
        }

        videoProgressRepository.save(progress);

        recalculateEnrollmentProgress(enrollment, course);

        return enrollmentMapper.toResponse(enrollment);
    }

    // ================= HELPER =================

    // Returns watchedSeconds properly clamped - doesn't allow progress to decrease, and doesn't allow
    // it to advance beyond what could be achieved by actually watching (see the explanation at the
    // declaration of the 3 constants above).
    //
    // IMPORTANT: REPORT_GRACE_SECONDS must be clamped by min(REPORT_GRACE_SECONDS, elapsedSeconds),
    // and must NOT be added straight into allowedMax like before - if added unconditionally, every
    // request (even one with elapsed~0s) would get a "free" +10s, so a client could spam a few dozen
    // POST progress requests back to back within 1-2 real seconds to accumulate this grace into
    // hundreds of seconds, breaking the entire anti-seek mechanism in strict mode. Clamping by elapsed
    // caps the total amount that can be added at ~ (1 + PLAYBACK_ALLOWANCE_MULTIPLIER) times the real
    // elapsed time, no matter how many requests are sent. Since the frontend reports currentTime as an
    // ABSOLUTE value every 8s (not a delta), the portion "lost" to this clamp on one report will be
    // caught up correctly on the next report - normal viewing (even at 2x speed) is unaffected, only
    // spamming is blocked.
    private int boundWatchedSeconds(VideoProgressEntity progress, int reportedSeconds) {

        int previous = progress.getWatchedSeconds();

        if (progress.getLastReportedAt() == null) {
            return Math.max(previous, Math.min(reportedSeconds, FIRST_REPORT_MAX_SECONDS));
        }

        long elapsedSeconds = Math.max(Duration.between(progress.getLastReportedAt(), LocalDateTime.now()).getSeconds(), 0);
        long allowedMax = previous
                + Math.round(elapsedSeconds * PLAYBACK_ALLOWANCE_MULTIPLIER)
                + Math.min(REPORT_GRACE_SECONDS, elapsedSeconds);

        return (int) Math.max(previous, Math.min(reportedSeconds, allowedMax));
    }

    // True if there is at least 1 video BEFORE this video (by order_index) that has a quiz currentUser
    // hasn't taken yet - sequential lock, see the explanation in listForViewing() (Module 08).
    private boolean isVideoLocked(CourseEntity course, CourseVideoEntity video, UserEntity currentUser) {
        return courseVideoRepository.findByCourseIdOrderByOrderIndexAsc(course.getId()).stream()
                .filter(v -> v.getOrderIndex() < video.getOrderIndex())
                .anyMatch(v -> isQuizPending(v, currentUser));
    }

    // True if this video has a quiz and currentUser hasn't submitted an attempt yet (regardless of
    // score - "must take it" rather than "must pass it", keeping the quiz low-pressure by design).
    private boolean isQuizPending(CourseVideoEntity video, UserEntity currentUser) {
        return lectureQuizRepository.findByVideoId(video.getId())
                .map(quiz -> !quizAttemptRepository.existsByQuiz_IdAndUser_Id(quiz.getId(), currentUser.getId()))
                .orElse(false);
    }

    private void recalculateEnrollmentProgress(EnrollmentEntity enrollment, CourseEntity course) {

        int totalVideos = courseVideoRepository.countByCourseId(course.getId());
        long completedVideos = videoProgressRepository.findByEnrollmentId(enrollment.getId()).stream()
                .filter(VideoProgressEntity::getCompleted)
                .count();

        int progressPercent = totalVideos == 0 ? 0 : (int) Math.round(completedVideos * 100.0 / totalVideos);
        enrollment.setProgressPercent(progressPercent);

        if (enrollment.getCompletedAt() == null && progressPercent >= course.getCompletionThresholdPercent()) {
            enrollment.setCompletedAt(LocalDateTime.now());
            certificateService.onCourseCompleted(enrollment.getUser().getId(), course.getId());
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

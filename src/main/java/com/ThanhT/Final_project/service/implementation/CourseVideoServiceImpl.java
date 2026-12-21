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

    // Chong gia mao tien do bang cach tua video (seek) thay vi xem that:
    // - Lan bao cao DAU TIEN cho 1 video chi duoc chap nhan toi da ngan nay giay (frontend bao
    //   cao moi 8s xem thuc te - xem REPORT_INTERVAL_SECONDS ben learn/[uuid]/page.tsx - nen mot
    //   bao cao dau tien lon hon nhieu chi co the den tu viec tua toi ngay sau khi mo video).
    // - Tu lan thu 2 tro di, watched_seconds chi duoc phep tang toi da theo thoi gian thuc da troi
    //   qua (nhan he so cho phep xem toc do x2, cong them thoi gian an toan cho do tre mang/tab bi
    //   throttle) - chan viec tua toi mot doan lon trong 1 khoang bao cao ngan.
    private static final int FIRST_REPORT_MAX_SECONDS = 15;
    private static final double PLAYBACK_ALLOWANCE_MULTIPLIER = 2.0;
    private static final int REPORT_GRACE_SECONDS = 10;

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

        // Xoa theo dung thu tu FK: quiz_attempts -> lecture_quizzes (cascade xoa cau hoi qua
        // orphanRemoval) -> video_progress -> chinh video. Khong xoa object tren S3 (ngoai pham vi
        // service nay, chi co S3Presigner khong co quyen delete) - object mo coi tren S3 la danh doi
        // chap nhan duoc, khong anh huong tinh dung cua du lieu ung dung.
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
                .orElse(null); // null khi chu so huu/admin xem truoc ma chua ghi danh

        List<CourseVideoEntity> orderedVideos = courseVideoRepository.findByCourseIdOrderByOrderIndexAsc(course.getId());

        // Khoa tuan tu: mot khi gap 1 video co quiz ma hoc vien chua lam, moi video SAU no bi khoa
        // cho toi khi quiz do duoc lam - xem giai thich chi tiet o isQuizPending() (Module 08).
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

        // Khoa hoc tat strict mode: khong gioi han toc do bao cao, chi giu quy tac khong lui tien do
        // (Math.max) vi do la ve sinh du lieu binh thuong, khong lien quan toi muc do nghiem ngat.
        int watchedSeconds = strict
                ? boundWatchedSeconds(progress, request.watchedSeconds())
                : Math.max(progress.getWatchedSeconds(), request.watchedSeconds());
        progress.setWatchedSeconds(watchedSeconds);
        progress.setLastReportedAt(LocalDateTime.now());

        boolean completed = video.getDurationSeconds() != null
                && watchedSeconds >= video.getDurationSeconds() * 0.9;
        progress.setCompleted(completed);

        // first_pass_completed la mot chieu (khong bao gio dat lai ve false) - mo khoa tua tu do
        // vinh vien sau khi da xem het lien tuc lan dau, dung watchedSeconds da bi gioi han hop ly
        // o boundWatchedSeconds() lam bang chung "xem that" (xem Module 08).
        //
        // QUAN TRONG: chi duoc set true khi dang O CHE DO STRICT va that su dat nguong - khong duoc
        // "tien" set true chi vi course dang tat strict, vi day la 1 chieu (khong reset lai duoc).
        // Neu lam vay, hoc vien tung xem 1 doan trong luc course tat strict se VINH VIEN duoc mo khoa
        // ke ca sau khi giang vien BAT LAI strict progress - dung dieu nguoc voi y dinh cua giang vien.
        // Trang thai "mo khoa vi course dang khong strict" phai luon duoc TINH DONG (frontend/day lam
        // o cho goi: !strict || firstPassCompleted), khong duoc GHI CUNG vao co nay.
        if (strict && !progress.getFirstPassCompleted()
                && video.getDurationSeconds() != null && watchedSeconds >= video.getDurationSeconds() * 0.98) {
            progress.setFirstPassCompleted(true);
        }

        videoProgressRepository.save(progress);

        recalculateEnrollmentProgress(enrollment, course);

        return enrollmentMapper.toResponse(enrollment);
    }

    // ================= HELPER =================

    // Tra ve watchedSeconds da duoc gioi han hop ly - khong cho lui tien do, va khong cho tien
    // vuot qua muc co the dat duoc bang xem thuc te (xem giai thich o khai bao 3 hang so tren).
    //
    // QUAN TRONG: REPORT_GRACE_SECONDS phai duoc gioi han boi min(REPORT_GRACE_SECONDS, elapsedSeconds),
    // KHONG duoc cong thang vao allowedMax nhu truoc - neu cong thang, moi request (ke ca elapsed~0s)
    // deu duoc +10s "mien phi", nen client co the spam vai chuc request POST progress lien tiep trong
    // 1-2s that su de don tich grace nay thanh hang tram giay, pha vo toan bo co che chong tua o strict
    // mode. Gioi han theo elapsed lam tong muc duoc cong them toi da ~ (1 + PLAYBACK_ALLOWANCE_MULTIPLIER)
    // lan thoi gian that da troi, bat ke gui bao nhieu request. Vi frontend bao cao currentTime TUYET DOI
    // moi 8s (khong phai delta), phan bi "mat" do gioi han nay o 1 lan bao cao se duoc bu lai dung o lan
    // bao cao ke tiep - xem that binh thuong (ke ca toc do 2x) khong bi anh huong, chi chan duoc spam.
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

    // True neu co it nhat 1 video TRUOC video nay (theo order_index) co quiz ma currentUser chua lam -
    // khoa tuan tu, xem giai thich o listForViewing() (Module 08).
    private boolean isVideoLocked(CourseEntity course, CourseVideoEntity video, UserEntity currentUser) {
        return courseVideoRepository.findByCourseIdOrderByOrderIndexAsc(course.getId()).stream()
                .filter(v -> v.getOrderIndex() < video.getOrderIndex())
                .anyMatch(v -> isQuizPending(v, currentUser));
    }

    // True neu video nay co quiz va currentUser chua nop bai lan nao (khong quan tam diem so -
    // "phai lam" chu khong phai "phai dat", giu dung tinh than quiz nhe nhang, khong ap luc).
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

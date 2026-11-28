package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.CourseCreateRequest;
import com.ThanhT.Final_project.dto.request.CourseUpdateRequest;
import com.ThanhT.Final_project.dto.response.CourseDetailResponse;
import com.ThanhT.Final_project.dto.response.CourseSummaryResponse;
import com.ThanhT.Final_project.dto.response.PageResponse;
import com.ThanhT.Final_project.dto.response.ThumbnailPresignResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CategoryEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.course.CourseVideoEntity;
import com.ThanhT.Final_project.enums.CourseStatus;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.CourseMapper;
import com.ThanhT.Final_project.mappers.CourseVideoMapper;
import com.ThanhT.Final_project.repositories.course.CategoryRepository;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.course.CourseVideoRepository;
import com.ThanhT.Final_project.service.interfaces.CourseService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CourseServiceImpl implements CourseService {

    CourseRepository courseRepository;
    CategoryRepository categoryRepository;
    CourseVideoRepository courseVideoRepository;
    CourseMapper courseMapper;
    CourseVideoMapper courseVideoMapper;
    CurrentUserProvider currentUserProvider;
    S3Presigner s3Presigner;

    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");
    private static final Pattern DIACRITICS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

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

    // ================= SEARCH =================
    // @Transactional bat buoc: open-in-view=false, ma CourseMapper doc lazy (category, instructor)
    // sau khi repository query da tra ve - khong co transaction se nem LazyInitializationException.
    @Override
    @Transactional
    public PageResponse<CourseSummaryResponse> search(String keyword, Long categoryId, int page, int size) {

        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        String normalizedKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();

        var result = courseRepository.search(CourseStatus.PUBLISHED, normalizedKeyword, categoryId, pageable)
                .map(course -> courseMapper.toSummary(course, resolveThumbnailUrl(course)));

        return PageResponse.of(result);
    }

    // ================= MY COURSES (instructor, moi trang thai ke ca DRAFT) =================
    @Override
    @Transactional
    public List<CourseSummaryResponse> myCourses() {

        UserEntity instructor = currentUserProvider.getCurrentUser();

        return courseRepository.findByInstructorIdOrderByCreatedAtDesc(instructor.getId()).stream()
                .map(course -> courseMapper.toSummary(course, resolveThumbnailUrl(course)))
                .toList();
    }

    // ================= DETAIL =================
    @Override
    @Transactional
    public CourseDetailResponse getDetail(UUID uuid) {

        CourseEntity course = courseRepository.findByUuid(uuid)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        if (course.getStatus() != CourseStatus.PUBLISHED && !isOwnerOrAdmin(course)) {
            // Khong tiet lo su ton tai cua course chua publish cho nguoi khong lien quan.
            throw new AppException(ErrorCode.COURSE_NOT_FOUND);
        }

        var videos = courseVideoRepository.findByCourseIdOrderByOrderIndexAsc(course.getId()).stream()
                // Chi tra metadata video, khong kem URL phat - phat qua endpoint /videos rieng sau khi ghi danh.
                .map(video -> courseVideoMapper.toResponse(video, null))
                .toList();

        return courseMapper.toDetail(course, videos, resolveThumbnailUrl(course));
    }

    // ================= CREATE =================
    @Override
    @Transactional
    public CourseSummaryResponse create(CourseCreateRequest request) {

        UserEntity instructor = currentUserProvider.getCurrentUser();

        CourseEntity course = new CourseEntity();
        course.setTitle(request.title());
        course.setDescription(request.description());
        course.setCategory(resolveCategory(request.categoryId()));
        course.setInstructor(instructor);
        course.setStatus(CourseStatus.DRAFT);
        applyPricing(course, request.price(), request.currency());
        course.setSlug(generateUniqueSlug(request.title()));
        course.setStrictProgressEnabled(request.strictProgressEnabled() != null ? request.strictProgressEnabled() : true);

        CourseEntity saved = courseRepository.save(course);
        return courseMapper.toSummary(saved, resolveThumbnailUrl(saved));
    }

    // ================= UPDATE =================
    @Override
    @Transactional
    public CourseSummaryResponse update(UUID uuid, CourseUpdateRequest request) {

        CourseEntity course = requireOwnedCourse(uuid);

        course.setTitle(request.title());
        course.setDescription(request.description());
        course.setCategory(resolveCategory(request.categoryId()));
        applyPricing(course, request.price(), request.currency());
        if (request.strictProgressEnabled() != null) {
            course.setStrictProgressEnabled(request.strictProgressEnabled());
        }

        CourseEntity saved = courseRepository.save(course);
        return courseMapper.toSummary(saved, resolveThumbnailUrl(saved));
    }

    // ================= PUBLISH =================
    @Override
    @Transactional
    public CourseSummaryResponse publish(UUID uuid) {

        CourseEntity course = requireOwnedCourse(uuid);

        if (course.getStatus() != CourseStatus.DRAFT) {
            throw new AppException(ErrorCode.COURSE_ALREADY_PUBLISHED);
        }

        course.setStatus(CourseStatus.PUBLISHED);

        CourseEntity saved = courseRepository.save(course);
        return courseMapper.toSummary(saved, resolveThumbnailUrl(saved));
    }

    // ================= UNPUBLISH (quay ve DRAFT) =================
    @Override
    @Transactional
    public CourseSummaryResponse unpublish(UUID uuid) {

        CourseEntity course = requireOwnedCourse(uuid);

        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new AppException(ErrorCode.COURSE_NOT_PUBLISHED);
        }

        course.setStatus(CourseStatus.DRAFT);

        CourseEntity saved = courseRepository.save(course);
        return courseMapper.toSummary(saved, resolveThumbnailUrl(saved));
    }

    // ================= ARCHIVE (admin, "xoa mem" - an khoi catalogue, giu nguyen du lieu) =================
    @Override
    @Transactional
    public CourseSummaryResponse archive(UUID uuid) {

        CourseEntity course = courseRepository.findByUuid(uuid)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        if (course.getStatus() == CourseStatus.ARCHIVED) {
            throw new AppException(ErrorCode.COURSE_ALREADY_ARCHIVED);
        }

        course.setStatus(CourseStatus.ARCHIVED);

        CourseEntity saved = courseRepository.save(course);
        return courseMapper.toSummary(saved, resolveThumbnailUrl(saved));
    }

    // ================= UNARCHIVE (admin, khoi phuc ve DRAFT) =================
    @Override
    @Transactional
    public CourseSummaryResponse unarchive(UUID uuid) {

        CourseEntity course = courseRepository.findByUuid(uuid)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        if (course.getStatus() != CourseStatus.ARCHIVED) {
            throw new AppException(ErrorCode.COURSE_NOT_ARCHIVED);
        }

        course.setStatus(CourseStatus.DRAFT);

        CourseEntity saved = courseRepository.save(course);
        return courseMapper.toSummary(saved, resolveThumbnailUrl(saved));
    }

    // ================= ADMIN SEARCH (moi course, bat ke status/chu so huu) =================
    @Override
    @Transactional
    public PageResponse<CourseSummaryResponse> adminSearch(
            CourseStatus status, String keyword, Long categoryId, UUID instructorUuid, int page, int size) {

        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        String normalizedKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();

        var result = courseRepository.adminSearch(status, normalizedKeyword, categoryId, instructorUuid, pageable)
                .map(course -> courseMapper.toSummary(course, resolveThumbnailUrl(course)));

        return PageResponse.of(result);
    }

    // ================= THUMBNAIL: PRESIGN UPLOAD =================
    @Override
    @Transactional
    public ThumbnailPresignResponse requestThumbnailUpload(UUID uuid) {

        CourseEntity course = requireOwnedCourse(uuid);

        // Key co dinh (khong doi moi lan) - upload lai la ghi de anh cu, khong tao rac tren S3.
        String key = "courses/%s/thumbnail".formatted(course.getUuid());

        return new ThumbnailPresignResponse(presignPut(key));
    }

    // ================= THUMBNAIL: COMPLETE UPLOAD =================
    @Override
    @Transactional
    public CourseSummaryResponse completeThumbnailUpload(UUID uuid) {

        CourseEntity course = requireOwnedCourse(uuid);

        course.setThumbnailKey("courses/%s/thumbnail".formatted(course.getUuid()));

        CourseEntity saved = courseRepository.save(course);
        return courseMapper.toSummary(saved, resolveThumbnailUrl(saved));
    }

    // ================= HELPER =================

    private CourseEntity requireOwnedCourse(UUID uuid) {

        CourseEntity course = courseRepository.findByUuid(uuid)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        UserEntity currentUser = currentUserProvider.getCurrentUser();

        if (!course.getInstructor().getId().equals(currentUser.getId()) && currentUser.getRole() != UserRole.ADMIN) {
            throw new AppException(ErrorCode.COURSE_NOT_OWNER);
        }

        return course;
    }

    private boolean isOwnerOrAdmin(CourseEntity course) {
        return currentUserProvider.getCurrentUserOptional()
                .map(user -> user.getRole() == UserRole.ADMIN || course.getInstructor().getId().equals(user.getId()))
                .orElse(false);
    }

    private CategoryEntity resolveCategory(Long categoryId) {
        if (categoryId == null) return null;

        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new AppException(ErrorCode.CATEGORY_NOT_FOUND));
    }

    private void applyPricing(CourseEntity course, BigDecimal price, String currency) {
        BigDecimal effectivePrice = price != null ? price : BigDecimal.ZERO;

        course.setPrice(effectivePrice);
        course.setCurrency(currency != null ? currency.toUpperCase() : "USD");
        course.setIsFree(effectivePrice.compareTo(BigDecimal.ZERO) == 0);
    }

    private String generateUniqueSlug(String title) {
        String base = slugify(title);
        String candidate = base;
        int suffix = 1;

        while (courseRepository.existsBySlug(candidate)) {
            candidate = base + "-" + (++suffix);
        }

        return candidate;
    }

    // Uu tien presign GET tu thumbnailKey (anh da upload qua flow moi) - fallback ve thumbnailUrl
    // tho (gia tri go tay tu truoc khi co tinh nang upload) neu chua tung upload anh nao.
    private String resolveThumbnailUrl(CourseEntity course) {
        if (course.getThumbnailKey() != null) {
            return presignGet(course.getThumbnailKey());
        }
        return course.getThumbnailUrl();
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

    private String slugify(String title) {
        String normalized = Normalizer.normalize(title, Normalizer.Form.NFD);
        String withoutDiacritics = DIACRITICS.matcher(normalized).replaceAll("");
        String slug = NON_ALNUM.matcher(withoutDiacritics.toLowerCase()).replaceAll("-");

        slug = slug.replaceAll("^-+|-+$", "");

        return slug.isBlank() ? UUID.randomUUID().toString() : slug;
    }
}

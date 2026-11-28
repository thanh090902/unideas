package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.CourseCreateRequest;
import com.ThanhT.Final_project.dto.request.CourseUpdateRequest;
import com.ThanhT.Final_project.dto.response.CourseSummaryResponse;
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
import com.ThanhT.Final_project.service.implementation.CourseServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseServiceImplTest {

    @Mock
    CourseRepository courseRepository;
    @Mock
    CategoryRepository categoryRepository;
    @Mock
    CourseVideoRepository courseVideoRepository;
    @Mock
    CourseMapper courseMapper;
    @Mock
    CourseVideoMapper courseVideoMapper;
    @Mock
    CurrentUserProvider currentUserProvider;
    @Mock
    software.amazon.awssdk.services.s3.presigner.S3Presigner s3Presigner;

    @InjectMocks
    CourseServiceImpl courseService;

    private UserEntity instructor(long id) {
        UserEntity user = new UserEntity();
        user.setId(id);
        user.setRole(UserRole.INSTRUCTOR);
        return user;
    }

    @Test
    void create_savesDraftCourseAsFree_whenPriceIsZero() {
        UserEntity instructor = instructor(1L);
        CourseCreateRequest request = new CourseCreateRequest("Java Co Ban", "desc", null, null, BigDecimal.ZERO, "USD", null);

        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(courseRepository.existsBySlug(any())).thenReturn(false);
        when(courseRepository.save(any(CourseEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseMapper.toSummary(any(), any())).thenAnswer(inv -> {
            CourseEntity c = inv.getArgument(0);
            return new CourseSummaryResponse(c.getUuid(), c.getTitle(), c.getSlug(), null, null, null, null, c.getStatus(), c.getPrice(), c.getCurrency(), c.getIsFree());
        });

        CourseSummaryResponse response = courseService.create(request);

        assertThat(response.status()).isEqualTo(CourseStatus.DRAFT);
        assertThat(response.isFree()).isTrue();
        assertThat(response.slug()).isEqualTo("java-co-ban");

        verify(courseRepository).save(argThat(c ->
                c.getStatus() == CourseStatus.DRAFT && c.getInstructor() == instructor));
    }

    @Test
    void create_marksNotFree_whenPriceIsPositive() {
        UserEntity instructor = instructor(1L);
        CourseCreateRequest request = new CourseCreateRequest("Spring Boot", null, null, null, new BigDecimal("19.99"), "usd", null);

        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(courseRepository.existsBySlug(any())).thenReturn(false);
        when(courseRepository.save(any(CourseEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseMapper.toSummary(any(), any())).thenAnswer(inv -> {
            CourseEntity c = inv.getArgument(0);
            return new CourseSummaryResponse(c.getUuid(), c.getTitle(), c.getSlug(), null, null, null, null, c.getStatus(), c.getPrice(), c.getCurrency(), c.getIsFree());
        });

        CourseSummaryResponse response = courseService.create(request);

        assertThat(response.isFree()).isFalse();
        assertThat(response.currency()).isEqualTo("USD");
    }

    @Test
    void create_appendsSuffix_whenSlugAlreadyExists() {
        UserEntity instructor = instructor(1L);
        CourseCreateRequest request = new CourseCreateRequest("Java Co Ban", null, null, null, BigDecimal.ZERO, "USD", null);

        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(courseRepository.existsBySlug("java-co-ban")).thenReturn(true);
        when(courseRepository.existsBySlug("java-co-ban-2")).thenReturn(false);
        when(courseRepository.save(any(CourseEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseMapper.toSummary(any(), any())).thenAnswer(inv -> {
            CourseEntity c = inv.getArgument(0);
            return new CourseSummaryResponse(c.getUuid(), c.getTitle(), c.getSlug(), null, null, null, null, c.getStatus(), c.getPrice(), c.getCurrency(), c.getIsFree());
        });

        CourseSummaryResponse response = courseService.create(request);

        assertThat(response.slug()).isEqualTo("java-co-ban-2");
    }

    @Test
    void myCourses_returnsOnlyCurrentInstructorCourses_regardlessOfStatus() {
        UserEntity instructor = instructor(1L);

        CourseEntity draft = new CourseEntity();
        draft.setStatus(CourseStatus.DRAFT);
        CourseEntity published = new CourseEntity();
        published.setStatus(CourseStatus.PUBLISHED);

        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(courseRepository.findByInstructorIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(draft, published));
        when(courseMapper.toSummary(eq(draft), any())).thenReturn(
                new CourseSummaryResponse(null, null, null, null, null, null, null, CourseStatus.DRAFT, null, null, false));
        when(courseMapper.toSummary(eq(published), any())).thenReturn(
                new CourseSummaryResponse(null, null, null, null, null, null, null, CourseStatus.PUBLISHED, null, null, false));

        List<CourseSummaryResponse> result = courseService.myCourses();

        assertThat(result).hasSize(2);
        assertThat(result).extracting(CourseSummaryResponse::status)
                .containsExactly(CourseStatus.DRAFT, CourseStatus.PUBLISHED);
    }

    @Test
    void update_throwsCourseNotOwner_whenCurrentUserIsNotInstructorOrAdmin() {
        UserEntity owner = instructor(1L);
        UserEntity intruder = instructor(2L);

        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setInstructor(owner);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(intruder);

        CourseUpdateRequest request = new CourseUpdateRequest("New title", null, null, null, BigDecimal.ZERO, "USD", null);

        assertThatThrownBy(() -> courseService.update(course.getUuid(), request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.COURSE_NOT_OWNER));

        verify(courseRepository, never()).save(any());
    }

    @Test
    void publish_transitionsDraftToPublished_whenOwnerPublishes() {
        UserEntity owner = instructor(1L);

        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setInstructor(owner);
        course.setStatus(CourseStatus.DRAFT);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(owner);
        when(courseRepository.save(any(CourseEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseMapper.toSummary(any(), any())).thenAnswer(inv -> {
            CourseEntity c = inv.getArgument(0);
            return new CourseSummaryResponse(c.getUuid(), c.getTitle(), c.getSlug(), null, null, null, null, c.getStatus(), c.getPrice(), c.getCurrency(), c.getIsFree());
        });

        CourseSummaryResponse response = courseService.publish(course.getUuid());

        assertThat(response.status()).isEqualTo(CourseStatus.PUBLISHED);
    }

    @Test
    void publish_throwsAlreadyPublished_whenCourseIsNotDraft() {
        UserEntity owner = instructor(1L);

        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setInstructor(owner);
        course.setStatus(CourseStatus.PUBLISHED);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(owner);

        assertThatThrownBy(() -> courseService.publish(course.getUuid()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.COURSE_ALREADY_PUBLISHED));
    }

    @Test
    void getDetail_throwsCourseNotFound_whenCourseIsDraftAndCallerIsAnonymous() {
        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setInstructor(instructor(1L));
        course.setStatus(CourseStatus.DRAFT);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUserOptional()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> courseService.getDetail(course.getUuid()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.COURSE_NOT_FOUND));
    }

    @Test
    void getDetail_returnsCourse_whenDraftButCallerIsOwner() {
        UserEntity owner = instructor(1L);

        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setInstructor(owner);
        course.setStatus(CourseStatus.DRAFT);
        course.setId(10L);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUserOptional()).thenReturn(Optional.of(owner));
        when(courseVideoRepository.findByCourseIdOrderByOrderIndexAsc(10L)).thenReturn(java.util.List.of());
        when(courseMapper.toDetail(any(), any(), any())).thenReturn(
                new com.ThanhT.Final_project.dto.response.CourseDetailResponse(
                        course.getUuid(), course.getTitle(), course.getSlug(), null, null, null, null, null,
                        course.getStatus(), course.getPrice(), course.getCurrency(), false, 90, true, java.util.List.of(), null, null));

        var response = courseService.getDetail(course.getUuid());

        assertThat(response.status()).isEqualTo(CourseStatus.DRAFT);
    }

    @Test
    void requestThumbnailUpload_returnsPresignedUrl_whenOwnerCalls() throws Exception {
        UserEntity owner = instructor(1L);
        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setInstructor(owner);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(owner);

        software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest presignedPut =
                mock(software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest.class);
        when(presignedPut.url()).thenReturn(new java.net.URL("https://example.com/thumbnail"));
        when(s3Presigner.presignPutObject(any(software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest.class)))
                .thenReturn(presignedPut);

        var response = courseService.requestThumbnailUpload(course.getUuid());

        assertThat(response.s3PresignedPutUrl()).isEqualTo("https://example.com/thumbnail");
    }

    @Test
    void completeThumbnailUpload_setsThumbnailKey_whenOwnerCalls() throws Exception {
        UserEntity owner = instructor(1L);
        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setInstructor(owner);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(owner);
        when(courseRepository.save(any(CourseEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest presignedGet =
                mock(software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest.class);
        when(presignedGet.url()).thenReturn(new java.net.URL("https://example.com/thumbnail-view"));
        when(s3Presigner.presignGetObject(any(software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest.class)))
                .thenReturn(presignedGet);
        when(courseMapper.toSummary(any(), any())).thenAnswer(inv -> {
            CourseEntity c = inv.getArgument(0);
            return new CourseSummaryResponse(c.getUuid(), c.getTitle(), c.getSlug(), inv.getArgument(1), null, null, null, c.getStatus(), c.getPrice(), c.getCurrency(), c.getIsFree());
        });

        var response = courseService.completeThumbnailUpload(course.getUuid());

        assertThat(course.getThumbnailKey()).isEqualTo("courses/" + course.getUuid() + "/thumbnail");
        assertThat(response.thumbnailUrl()).isEqualTo("https://example.com/thumbnail-view");
    }

    @Test
    void update_allowsAdmin_whenCourseBelongsToAnotherInstructor() {
        UserEntity owner = instructor(1L);
        UserEntity admin = new UserEntity();
        admin.setId(99L);
        admin.setRole(UserRole.ADMIN);

        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setInstructor(owner);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(admin);
        when(courseRepository.save(any(CourseEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseMapper.toSummary(any(), any())).thenAnswer(inv -> {
            CourseEntity c = inv.getArgument(0);
            return new CourseSummaryResponse(c.getUuid(), c.getTitle(), c.getSlug(), null, null, null, null, c.getStatus(), c.getPrice(), c.getCurrency(), c.getIsFree());
        });

        CourseUpdateRequest request = new CourseUpdateRequest("Admin edited title", null, null, null, BigDecimal.ZERO, "USD", null);

        CourseSummaryResponse response = courseService.update(course.getUuid(), request);

        assertThat(response.title()).isEqualTo("Admin edited title");
    }

    @Test
    void unpublish_transitionsPublishedToDraft_whenOwnerUnpublishes() {
        UserEntity owner = instructor(1L);
        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setInstructor(owner);
        course.setStatus(CourseStatus.PUBLISHED);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(owner);
        when(courseRepository.save(any(CourseEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseMapper.toSummary(any(), any())).thenAnswer(inv -> {
            CourseEntity c = inv.getArgument(0);
            return new CourseSummaryResponse(c.getUuid(), c.getTitle(), c.getSlug(), null, null, null, null, c.getStatus(), c.getPrice(), c.getCurrency(), c.getIsFree());
        });

        CourseSummaryResponse response = courseService.unpublish(course.getUuid());

        assertThat(response.status()).isEqualTo(CourseStatus.DRAFT);
    }

    @Test
    void unpublish_throwsCourseNotPublished_whenCourseIsDraft() {
        UserEntity owner = instructor(1L);
        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setInstructor(owner);
        course.setStatus(CourseStatus.DRAFT);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(owner);

        assertThatThrownBy(() -> courseService.unpublish(course.getUuid()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.COURSE_NOT_PUBLISHED));
    }

    @Test
    void archive_setsArchivedStatus_regardlessOfOwnership() {
        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setInstructor(instructor(1L));
        course.setStatus(CourseStatus.PUBLISHED);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(courseRepository.save(any(CourseEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseMapper.toSummary(any(), any())).thenAnswer(inv -> {
            CourseEntity c = inv.getArgument(0);
            return new CourseSummaryResponse(c.getUuid(), c.getTitle(), c.getSlug(), null, null, null, null, c.getStatus(), c.getPrice(), c.getCurrency(), c.getIsFree());
        });

        CourseSummaryResponse response = courseService.archive(course.getUuid());

        assertThat(response.status()).isEqualTo(CourseStatus.ARCHIVED);
        verify(currentUserProvider, never()).getCurrentUser();
    }

    @Test
    void archive_throwsAlreadyArchived_whenCourseIsAlreadyArchived() {
        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setInstructor(instructor(1L));
        course.setStatus(CourseStatus.ARCHIVED);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));

        assertThatThrownBy(() -> courseService.archive(course.getUuid()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.COURSE_ALREADY_ARCHIVED));
    }

    @Test
    void unarchive_transitionsArchivedToDraft() {
        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setInstructor(instructor(1L));
        course.setStatus(CourseStatus.ARCHIVED);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));
        when(courseRepository.save(any(CourseEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(courseMapper.toSummary(any(), any())).thenAnswer(inv -> {
            CourseEntity c = inv.getArgument(0);
            return new CourseSummaryResponse(c.getUuid(), c.getTitle(), c.getSlug(), null, null, null, null, c.getStatus(), c.getPrice(), c.getCurrency(), c.getIsFree());
        });

        CourseSummaryResponse response = courseService.unarchive(course.getUuid());

        assertThat(response.status()).isEqualTo(CourseStatus.DRAFT);
    }

    @Test
    void unarchive_throwsCourseNotArchived_whenCourseIsNotArchived() {
        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setInstructor(instructor(1L));
        course.setStatus(CourseStatus.DRAFT);

        when(courseRepository.findByUuid(course.getUuid())).thenReturn(Optional.of(course));

        assertThatThrownBy(() -> courseService.unarchive(course.getUuid()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.COURSE_NOT_ARCHIVED));
    }

    @Test
    void adminSearch_passesFiltersThrough_andMapsResults() {
        CourseEntity course = new CourseEntity();
        course.setUuid(UUID.randomUUID());
        course.setStatus(CourseStatus.DRAFT);
        Page<CourseEntity> page = new PageImpl<>(List.of(course));
        UUID instructorUuid = UUID.randomUUID();

        when(courseRepository.adminSearch(eq(CourseStatus.DRAFT), eq("java"), eq(2L), eq(instructorUuid), any()))
                .thenReturn(page);
        when(courseMapper.toSummary(any(), any())).thenAnswer(inv -> {
            CourseEntity c = inv.getArgument(0);
            return new CourseSummaryResponse(c.getUuid(), c.getTitle(), c.getSlug(), null, null, null, null, c.getStatus(), c.getPrice(), c.getCurrency(), c.getIsFree());
        });

        var result = courseService.adminSearch(CourseStatus.DRAFT, "java", 2L, instructorUuid, 0, 20);

        assertThat(result.content()).hasSize(1);
        assertThat(result.content().get(0).status()).isEqualTo(CourseStatus.DRAFT);
    }
}

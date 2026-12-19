package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.PostCreateRequest;
import com.ThanhT.Final_project.dto.request.PostModerateRequest;
import com.ThanhT.Final_project.dto.response.PostResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import com.ThanhT.Final_project.enums.PostStatus;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.PostMapper;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.discussion.CoursePostRepository;
import com.ThanhT.Final_project.service.implementation.CoursePostServiceImpl;
import com.ThanhT.Final_project.service.interfaces.AiModerationService;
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
class CoursePostServiceImplTest {

    @Mock
    CourseRepository courseRepository;
    @Mock
    CoursePostRepository coursePostRepository;
    @Mock
    AiModerationService aiModerationService;
    @Mock
    CurrentUserProvider currentUserProvider;

    PostMapper postMapper = new PostMapper();

    CoursePostServiceImpl coursePostService;

    UUID courseUuid = UUID.randomUUID();
    UserEntity instructor;
    UserEntity student;
    CourseEntity course;

    @BeforeEach
    void setUp() {
        coursePostService = new CoursePostServiceImpl(
                courseRepository, coursePostRepository, aiModerationService, postMapper, currentUserProvider
        );

        instructor = new UserEntity();
        instructor.setId(1L);
        instructor.setUuid(UUID.randomUUID());
        instructor.setRole(UserRole.INSTRUCTOR);
        instructor.setFullName("Instructor A");

        student = new UserEntity();
        student.setId(2L);
        student.setUuid(UUID.randomUUID());
        student.setRole(UserRole.STUDENT);
        student.setFullName("Student B");

        course = new CourseEntity();
        course.setId(10L);
        course.setUuid(courseUuid);
        course.setInstructor(instructor);
        course.setTitle("Java co ban");
    }

    @Test
    void create_savesApprovedPost_whenAiApprovesAndNotUrgent() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(aiModerationService.moderate("noi dung binh thuong"))
                .thenReturn(new AiModerationService.ModerationResult(true));
        when(aiModerationService.detectUrgency("noi dung binh thuong"))
                .thenReturn(new AiModerationService.UrgencyResult(false, null));

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("noi dung binh thuong"));

        assertThat(response.status()).isEqualTo(PostStatus.APPROVED);
        assertThat(response.isUrgent()).isFalse();
        verify(coursePostRepository).save(any(CoursePostEntity.class));
    }

    @Test
    void create_savesRejectedPost_whenAiRejects() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(aiModerationService.moderate("spam"))
                .thenReturn(new AiModerationService.ModerationResult(false));
        when(aiModerationService.detectUrgency("spam"))
                .thenReturn(new AiModerationService.UrgencyResult(false, null));

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("spam"));

        assertThat(response.status()).isEqualTo(PostStatus.REJECTED);
    }

    // Day 5A chi luu lai co/khong co ket qua urgent tren chinh bai viet - viec tao escalation +
    // bao giang vien real-time la cua Day 5B (xem TODO trong CoursePostServiceImpl.create()).
    @Test
    void create_setsIsUrgentTrue_whenAiDetectsUrgent() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(aiModerationService.moderate("can giup khan cap"))
                .thenReturn(new AiModerationService.ModerationResult(true));
        when(aiModerationService.detectUrgency("can giup khan cap"))
                .thenReturn(new AiModerationService.UrgencyResult(true, "khan cap"));

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("can giup khan cap"));

        assertThat(response.isUrgent()).isTrue();
        verify(coursePostRepository).save(argThat(CoursePostEntity::getIsUrgent));
    }

    @Test
    void create_throws_whenCourseNotFound() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> coursePostService.create(courseUuid, new PostCreateRequest("x")))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.COURSE_NOT_FOUND);
    }

    @Test
    void list_returnsOnlyApproved_whenCallerIsNotOwnerOrAdmin() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(coursePostRepository.findByCourse_IdAndStatusOrderByCreatedAtDesc(10L, PostStatus.APPROVED))
                .thenReturn(List.of(approvedPost()));

        List<PostResponse> result = coursePostService.list(courseUuid);

        assertThat(result).hasSize(1);
        verify(coursePostRepository, never()).findByCourse_IdOrderByCreatedAtDesc(any());
    }

    @Test
    void list_returnsAllStatuses_whenCallerIsCourseInstructor() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(coursePostRepository.findByCourse_IdOrderByCreatedAtDesc(10L))
                .thenReturn(List.of(approvedPost(), rejectedPost()));

        List<PostResponse> result = coursePostService.list(courseUuid);

        assertThat(result).hasSize(2);
    }

    @Test
    void moderate_updatesStatus_whenCallerIsCourseInstructor() {
        UUID postUuid = UUID.randomUUID();
        CoursePostEntity post = approvedPost();
        post.setUuid(postUuid);
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);

        PostResponse response = coursePostService.moderate(postUuid,
                new PostModerateRequest(PostModerateRequest.ModerationDecision.REJECT));

        assertThat(response.status()).isEqualTo(PostStatus.REJECTED);
        verify(coursePostRepository).save(post);
    }

    @Test
    void moderate_throwsForbidden_whenCallerIsNotOwnerOrAdmin() {
        UUID postUuid = UUID.randomUUID();
        CoursePostEntity post = approvedPost();
        post.setUuid(postUuid);
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);

        assertThatThrownBy(() -> coursePostService.moderate(postUuid,
                new PostModerateRequest(PostModerateRequest.ModerationDecision.APPROVE)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.POST_MODERATE_NOT_ALLOWED);
    }

    @Test
    void moderate_throws_whenPostNotFound() {
        UUID postUuid = UUID.randomUUID();
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> coursePostService.moderate(postUuid,
                new PostModerateRequest(PostModerateRequest.ModerationDecision.APPROVE)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.POST_NOT_FOUND);
    }

    private CoursePostEntity approvedPost() {
        CoursePostEntity post = new CoursePostEntity();
        post.setId(100L);
        post.setUuid(UUID.randomUUID());
        post.setCourse(course);
        post.setAuthor(student);
        post.setContent("noi dung");
        post.setStatus(PostStatus.APPROVED);
        post.setIsUrgent(false);
        return post;
    }

    private CoursePostEntity rejectedPost() {
        CoursePostEntity post = approvedPost();
        post.setStatus(PostStatus.REJECTED);
        return post;
    }
}

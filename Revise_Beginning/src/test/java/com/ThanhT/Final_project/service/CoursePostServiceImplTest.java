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
import com.ThanhT.Final_project.mq.urgency.UrgencyEventProducer;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.discussion.CoursePostRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.repositories.urgency.UrgencyEscalationRepository;
import com.ThanhT.Final_project.service.implementation.CoursePostServiceImpl;
import com.ThanhT.Final_project.service.interfaces.AiModerationService;
import com.ThanhT.Final_project.service.interfaces.NotificationService;
import com.ThanhT.Final_project.service.interfaces.ReactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CoursePostServiceImplTest {

    @Mock
    CourseRepository courseRepository;
    @Mock
    CoursePostRepository coursePostRepository;
    @Mock
    UrgencyEscalationRepository urgencyEscalationRepository;
    @Mock
    AiModerationService aiModerationService;
    @Mock
    UrgencyEventProducer urgencyEventProducer;
    @Mock
    CurrentUserProvider currentUserProvider;
    @Mock
    ReactionService reactionService;
    @Mock
    EnrollmentRepository enrollmentRepository;
    @Mock
    SimpMessagingTemplate messagingTemplate;
    @Mock
    NotificationService notificationService;

    PostMapper postMapper = new PostMapper();

    CoursePostServiceImpl coursePostService;

    UUID courseUuid = UUID.randomUUID();
    UserEntity instructor;
    UserEntity student;
    CourseEntity course;

    @BeforeEach
    void setUp() {
        coursePostService = new CoursePostServiceImpl(
                courseRepository, coursePostRepository, urgencyEscalationRepository, enrollmentRepository,
                aiModerationService, urgencyEventProducer, postMapper, currentUserProvider, reactionService,
                messagingTemplate, notificationService
        );
        // sla-minutes doc qua @Value, khong co Spring context trong unit test nen set truc tiep bang reflection
        setSlaMinutes(coursePostService, 120);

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

    private void setSlaMinutes(CoursePostServiceImpl target, int value) {
        try {
            var field = CoursePostServiceImpl.class.getDeclaredField("slaMinutes");
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void create_savesApprovedPost_whenAiApprovesAndNotUrgent() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(2L, 10L)).thenReturn(true);
        when(aiModerationService.moderate("noi dung binh thuong"))
                .thenReturn(new AiModerationService.ModerationResult(true));
        when(aiModerationService.detectUrgency("noi dung binh thuong"))
                .thenReturn(new AiModerationService.UrgencyResult(false, null));

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("noi dung binh thuong"));

        assertThat(response.status()).isEqualTo(PostStatus.APPROVED);
        assertThat(response.isUrgent()).isFalse();
        verify(coursePostRepository).save(any(CoursePostEntity.class));
        verify(urgencyEscalationRepository, never()).save(any());
        verify(urgencyEventProducer, never()).publishUrgentDetected(any());
        verify(messagingTemplate).convertAndSend(eq("/topic/course.%s.discussion".formatted(courseUuid)), any(Object.class));
        verify(notificationService).notifyNewPost(any(CoursePostEntity.class));
    }

    @Test
    void create_savesRejectedPost_whenAiRejects() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(2L, 10L)).thenReturn(true);
        when(aiModerationService.moderate("spam"))
                .thenReturn(new AiModerationService.ModerationResult(false));
        when(aiModerationService.detectUrgency("spam"))
                .thenReturn(new AiModerationService.UrgencyResult(false, null));

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("spam"));

        assertThat(response.status()).isEqualTo(PostStatus.REJECTED);
    }

    @Test
    void create_createsEscalationAndPublishesEvent_whenAiDetectsUrgent() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(2L, 10L)).thenReturn(true);
        when(aiModerationService.moderate("can giup khan cap"))
                .thenReturn(new AiModerationService.ModerationResult(true));
        when(aiModerationService.detectUrgency("can giup khan cap"))
                .thenReturn(new AiModerationService.UrgencyResult(true, "khan cap"));

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("can giup khan cap"));

        assertThat(response.isUrgent()).isTrue();
        verify(urgencyEscalationRepository).save(argThat(escalation ->
                escalation.getInstructor().equals(instructor) && escalation.getSlaMinutes() == 120));
        verify(urgencyEventProducer).publishUrgentDetected(any());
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
    void create_marksInstructorAuthor_whenCurrentUserIsCourseInstructor() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);
        when(aiModerationService.moderate("bai cua giang vien"))
                .thenReturn(new AiModerationService.ModerationResult(true));
        when(aiModerationService.detectUrgency("bai cua giang vien"))
                .thenReturn(new AiModerationService.UrgencyResult(false, null));

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("bai cua giang vien"));

        assertThat(response.isInstructorAuthor()).isTrue();
        assertThat(response.isAdminAuthor()).isFalse();
    }

    @Test
    void create_marksAdminAuthor_whenCurrentUserIsAdmin() {
        UserEntity admin = new UserEntity();
        admin.setId(3L);
        admin.setUuid(UUID.randomUUID());
        admin.setRole(UserRole.ADMIN);
        admin.setFullName("Admin C");

        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(admin);
        when(aiModerationService.moderate("bai cua admin"))
                .thenReturn(new AiModerationService.ModerationResult(true));
        when(aiModerationService.detectUrgency("bai cua admin"))
                .thenReturn(new AiModerationService.UrgencyResult(false, null));

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("bai cua admin"));

        assertThat(response.isAdminAuthor()).isTrue();
        assertThat(response.isInstructorAuthor()).isFalse();
    }

    @Test
    void create_noBadges_whenCurrentUserIsPlainStudent() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(2L, 10L)).thenReturn(true);
        when(aiModerationService.moderate("bai cua sinh vien"))
                .thenReturn(new AiModerationService.ModerationResult(true));
        when(aiModerationService.detectUrgency("bai cua sinh vien"))
                .thenReturn(new AiModerationService.UrgencyResult(false, null));

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("bai cua sinh vien"));

        assertThat(response.isInstructorAuthor()).isFalse();
        assertThat(response.isAdminAuthor()).isFalse();
    }

    @Test
    void create_throwsAccessDenied_whenCallerIsNotEnrolledOwnerOrAdmin() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(2L, 10L)).thenReturn(false);

        assertThatThrownBy(() -> coursePostService.create(courseUuid, new PostCreateRequest("x")))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.DISCUSSION_ACCESS_DENIED);

        verify(coursePostRepository, never()).save(any());
    }

    @Test
    void list_throwsAccessDenied_whenCallerIsNotEnrolledOwnerOrAdmin() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(2L, 10L)).thenReturn(false);

        assertThatThrownBy(() -> coursePostService.list(courseUuid))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.DISCUSSION_ACCESS_DENIED);
    }

    @Test
    void list_returnsOnlyApproved_whenCallerIsNotOwnerOrAdmin() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(enrollmentRepository.existsByUserIdAndCourseId(2L, 10L)).thenReturn(true);
        when(coursePostRepository.findByCourse_IdAndStatusOrderByCreatedAtDesc(10L, PostStatus.APPROVED))
                .thenReturn(List.of(approvedPost()));
        when(reactionService.summarizeForPosts(anyList())).thenReturn(Map.of());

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
        when(reactionService.summarizeForPosts(anyList())).thenReturn(Map.of());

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
        when(reactionService.summarizeForPosts(anyList())).thenReturn(Map.of());

        PostResponse response = coursePostService.moderate(postUuid,
                new PostModerateRequest(PostModerateRequest.ModerationDecision.REJECT));

        assertThat(response.status()).isEqualTo(PostStatus.REJECTED);
        verify(coursePostRepository).save(post);
        verify(messagingTemplate).convertAndSend(eq("/topic/course.%s.discussion".formatted(courseUuid)), any(Object.class));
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

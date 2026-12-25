package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.PostCreateRequest;
import com.ThanhT.Final_project.dto.request.PostModerateRequest;
import com.ThanhT.Final_project.dto.response.PostResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import com.ThanhT.Final_project.entities.discussion.PostCommentEntity;
import com.ThanhT.Final_project.enums.PostStatus;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.PostMapper;
import com.ThanhT.Final_project.mq.urgency.UrgencyEventProducer;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.discussion.CoursePostRepository;
import com.ThanhT.Final_project.repositories.discussion.PostCommentRepository;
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
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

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
    PostCommentRepository postCommentRepository;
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
    SimpMessagingTemplate messagingTemplate;
    @Mock
    NotificationService notificationService;
    @Mock
    S3Presigner s3Presigner;

    PostMapper postMapper = new PostMapper();

    CoursePostServiceImpl coursePostService;

    UUID courseUuid = UUID.randomUUID();
    UserEntity instructor;
    UserEntity student;
    CourseEntity course;

    @BeforeEach
    void setUp() {
        coursePostService = new CoursePostServiceImpl(
                courseRepository, coursePostRepository, postCommentRepository, urgencyEscalationRepository,
                aiModerationService, urgencyEventProducer, postMapper, currentUserProvider, reactionService,
                messagingTemplate, notificationService, s3Presigner
        );
        // sla-minutes is read via @Value; there's no Spring context in a unit test, so set it directly via reflection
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
        when(aiModerationService.moderate("noi dung binh thuong"))
                .thenReturn(new AiModerationService.ModerationResult(true));
        when(aiModerationService.detectUrgency("noi dung binh thuong"))
                .thenReturn(new AiModerationService.UrgencyResult(false, null));

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("noi dung binh thuong", null));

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
        when(aiModerationService.moderate("spam"))
                .thenReturn(new AiModerationService.ModerationResult(false));
        when(aiModerationService.detectUrgency("spam"))
                .thenReturn(new AiModerationService.UrgencyResult(false, null));

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("spam", null));

        assertThat(response.status()).isEqualTo(PostStatus.REJECTED);
    }

    @Test
    void create_createsEscalationAndPublishesEvent_whenAiDetectsUrgent() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(aiModerationService.moderate("can giup khan cap"))
                .thenReturn(new AiModerationService.ModerationResult(true));
        when(aiModerationService.detectUrgency("can giup khan cap"))
                .thenReturn(new AiModerationService.UrgencyResult(true, "khan cap"));

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("can giup khan cap", null));

        assertThat(response.isUrgent()).isTrue();
        verify(urgencyEscalationRepository).save(argThat(escalation ->
                escalation.getInstructor().equals(instructor) && escalation.getSlaMinutes() == 120));
        verify(urgencyEventProducer).publishUrgentDetected(any());
    }

    @Test
    void create_throws_whenCourseNotFound() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> coursePostService.create(courseUuid, new PostCreateRequest("x", null)))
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

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("bai cua giang vien", null));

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

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("bai cua admin", null));

        assertThat(response.isAdminAuthor()).isTrue();
        assertThat(response.isInstructorAuthor()).isFalse();
    }

    @Test
    void create_noBadges_whenCurrentUserIsPlainStudent() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(aiModerationService.moderate("bai cua sinh vien"))
                .thenReturn(new AiModerationService.ModerationResult(true));
        when(aiModerationService.detectUrgency("bai cua sinh vien"))
                .thenReturn(new AiModerationService.UrgencyResult(false, null));

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("bai cua sinh vien", null));

        assertThat(response.isInstructorAuthor()).isFalse();
        assertThat(response.isAdminAuthor()).isFalse();
    }

    @Test
    void list_returnsOnlyApproved_whenCallerIsNotOwnerOrAdmin() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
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

    @Test
    void presignAttachment_returnsKeyAndUploadUrl_forImageContentType() throws Exception {
        when(currentUserProvider.getCurrentUser()).thenReturn(student);

        software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest presignedPut =
                mock(software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest.class);
        when(presignedPut.url()).thenReturn(new java.net.URL("https://example.com/attachment"));
        when(s3Presigner.presignPutObject(any(software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest.class)))
                .thenReturn(presignedPut);

        var response = coursePostService.presignAttachment(
                new com.ThanhT.Final_project.dto.request.AttachmentPresignRequest("image/png"));

        assertThat(response.uploadUrl()).isEqualTo("https://example.com/attachment");
        assertThat(response.key()).startsWith("discussion/" + student.getUuid() + "/");
    }

    @Test
    void presignAttachment_throws_whenContentTypeIsNotImage() {
        assertThatThrownBy(() -> coursePostService.presignAttachment(
                new com.ThanhT.Final_project.dto.request.AttachmentPresignRequest("application/pdf")))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_ATTACHMENT_TYPE);
    }

    @Test
    void create_resolvesImageUrl_whenImageKeyProvided() throws Exception {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(aiModerationService.moderate("co anh dinh kem"))
                .thenReturn(new AiModerationService.ModerationResult(true));
        when(aiModerationService.detectUrgency("co anh dinh kem"))
                .thenReturn(new AiModerationService.UrgencyResult(false, null));

        software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest presignedGet =
                mock(software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest.class);
        when(presignedGet.url()).thenReturn(new java.net.URL("https://example.com/post-image"));
        when(s3Presigner.presignGetObject(any(software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest.class)))
                .thenReturn(presignedGet);

        PostResponse response = coursePostService.create(courseUuid,
                new PostCreateRequest("co anh dinh kem", "discussion/some-uuid/image-key"));

        assertThat(response.imageUrl()).isEqualTo("https://example.com/post-image");
    }

    @Test
    void create_imageUrlIsNull_whenNoImageKeyProvided() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(student);
        when(aiModerationService.moderate("khong anh"))
                .thenReturn(new AiModerationService.ModerationResult(true));
        when(aiModerationService.detectUrgency("khong anh"))
                .thenReturn(new AiModerationService.UrgencyResult(false, null));

        PostResponse response = coursePostService.create(courseUuid, new PostCreateRequest("khong anh", null));

        assertThat(response.imageUrl()).isNull();
        verifyNoInteractions(s3Presigner);
    }

    @Test
    void list_returnsCommentCountPerPost() {
        when(courseRepository.findByUuid(courseUuid)).thenReturn(Optional.of(course));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);

        CoursePostEntity postWithComments = approvedPost();
        CoursePostEntity postWithoutComments = approvedPost();
        postWithoutComments.setId(101L);
        postWithoutComments.setUuid(UUID.randomUUID());

        when(coursePostRepository.findByCourse_IdOrderByCreatedAtDesc(10L))
                .thenReturn(List.of(postWithComments, postWithoutComments));
        when(reactionService.summarizeForPosts(anyList())).thenReturn(Map.of());

        PostCommentEntity comment1 = new PostCommentEntity();
        comment1.setPost(postWithComments);
        PostCommentEntity comment2 = new PostCommentEntity();
        comment2.setPost(postWithComments);
        when(postCommentRepository.findByPost_IdIn(anyList())).thenReturn(List.of(comment1, comment2));

        List<PostResponse> result = coursePostService.list(courseUuid);

        PostResponse withComments = result.stream().filter(r -> r.uuid().equals(postWithComments.getUuid())).findFirst().get();
        PostResponse withoutComments = result.stream().filter(r -> r.uuid().equals(postWithoutComments.getUuid())).findFirst().get();

        assertThat(withComments.commentCount()).isEqualTo(2L);
        assertThat(withoutComments.commentCount()).isEqualTo(0L);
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

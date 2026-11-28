package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.CommentCreateRequest;
import com.ThanhT.Final_project.dto.response.CommentResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import com.ThanhT.Final_project.entities.discussion.PostCommentEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.CommentMapper;
import com.ThanhT.Final_project.repositories.discussion.CoursePostRepository;
import com.ThanhT.Final_project.repositories.discussion.PostCommentRepository;
import com.ThanhT.Final_project.service.implementation.PostCommentServiceImpl;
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
class PostCommentServiceImplTest {

    @Mock
    CoursePostRepository coursePostRepository;
    @Mock
    PostCommentRepository postCommentRepository;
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

    CommentMapper commentMapper = new CommentMapper();

    PostCommentServiceImpl postCommentService;

    UUID postUuid = UUID.randomUUID();
    UserEntity author;
    UserEntity instructor;
    CourseEntity course;
    CoursePostEntity post;

    @BeforeEach
    void setUp() {
        postCommentService = new PostCommentServiceImpl(
                coursePostRepository, postCommentRepository, commentMapper,
                currentUserProvider, reactionService, messagingTemplate, notificationService, s3Presigner
        );

        author = new UserEntity();
        author.setId(1L);
        author.setUuid(UUID.randomUUID());
        author.setRole(UserRole.STUDENT);
        author.setFullName("Student A");

        instructor = new UserEntity();
        instructor.setId(2L);
        instructor.setUuid(UUID.randomUUID());
        instructor.setRole(UserRole.INSTRUCTOR);
        instructor.setFullName("Instructor B");

        course = new CourseEntity();
        course.setId(10L);
        course.setUuid(UUID.randomUUID());
        course.setInstructor(instructor);

        post = new CoursePostEntity();
        post.setId(50L);
        post.setUuid(postUuid);
        post.setCourse(course);
    }

    @Test
    void create_savesComment_whenPostExists() {
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(currentUserProvider.getCurrentUser()).thenReturn(author);

        CommentResponse response = postCommentService.create(postUuid, new CommentCreateRequest("noi dung binh luan", null, null));

        assertThat(response.content()).isEqualTo("noi dung binh luan");
        assertThat(response.authorName()).isEqualTo("Student A");
        verify(postCommentRepository).save(any(PostCommentEntity.class));
        verify(messagingTemplate).convertAndSend(eq("/topic/course.%s.discussion".formatted(course.getUuid())), any(Object.class));
        verify(notificationService).notifyNewComment(any(PostCommentEntity.class));
    }

    @Test
    void create_throws_whenPostNotFound() {
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> postCommentService.create(postUuid, new CommentCreateRequest("x", null, null)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.POST_NOT_FOUND);

        verify(postCommentRepository, never()).save(any());
    }

    @Test
    void list_returnsCommentsInAscendingOrder() {
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        PostCommentEntity c1 = comment("comment 1");
        PostCommentEntity c2 = comment("comment 2");
        when(postCommentRepository.findByPost_IdOrderByCreatedAtAsc(50L)).thenReturn(List.of(c1, c2));
        when(reactionService.summarizeForComments(anyList())).thenReturn(Map.of());

        List<CommentResponse> result = postCommentService.list(postUuid);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).content()).isEqualTo("comment 1");
        assertThat(result.get(1).content()).isEqualTo("comment 2");
    }

    @Test
    void list_throws_whenPostNotFound() {
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> postCommentService.list(postUuid))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.POST_NOT_FOUND);
    }

    @Test
    void create_marksInstructorAuthor_whenCurrentUserIsCourseInstructor() {
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(currentUserProvider.getCurrentUser()).thenReturn(instructor);

        CommentResponse response = postCommentService.create(postUuid, new CommentCreateRequest("tra loi cua giang vien", null, null));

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

        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(currentUserProvider.getCurrentUser()).thenReturn(admin);

        CommentResponse response = postCommentService.create(postUuid, new CommentCreateRequest("binh luan cua admin", null, null));

        assertThat(response.isAdminAuthor()).isTrue();
        assertThat(response.isInstructorAuthor()).isFalse();
    }

    @Test
    void create_noBadges_whenCurrentUserIsPlainStudent() {
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(currentUserProvider.getCurrentUser()).thenReturn(author);

        CommentResponse response = postCommentService.create(postUuid, new CommentCreateRequest("binh luan cua sinh vien", null, null));

        assertThat(response.isInstructorAuthor()).isFalse();
        assertThat(response.isAdminAuthor()).isFalse();
    }

    @Test
    void create_attachesToParent_whenParentUuidIsTopLevel() {
        UUID parentUuid = UUID.randomUUID();
        PostCommentEntity parent = comment("comment goc");
        parent.setUuid(parentUuid);

        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(currentUserProvider.getCurrentUser()).thenReturn(author);
        when(postCommentRepository.findByUuid(parentUuid)).thenReturn(Optional.of(parent));

        CommentResponse response = postCommentService.create(postUuid,
                new CommentCreateRequest("@Student A reply nhe", parentUuid, null));

        assertThat(response.parentCommentUuid()).isEqualTo(parentUuid);
        verify(postCommentRepository).save(argThat(c -> c.getParentComment() == parent));
    }

    @Test
    void create_throwsCommentNotFound_whenParentUuidDoesNotExist() {
        UUID parentUuid = UUID.randomUUID();
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(currentUserProvider.getCurrentUser()).thenReturn(author);
        when(postCommentRepository.findByUuid(parentUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> postCommentService.create(postUuid,
                new CommentCreateRequest("reply", parentUuid, null)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.COMMENT_NOT_FOUND);

        verify(postCommentRepository, never()).save(any());
    }

    @Test
    void create_throwsCommentNotFound_whenParentBelongsToDifferentPost() {
        UUID parentUuid = UUID.randomUUID();
        CoursePostEntity otherPost = new CoursePostEntity();
        otherPost.setId(999L);
        PostCommentEntity parentOnOtherPost = comment("comment o bai khac");
        parentOnOtherPost.setUuid(parentUuid);
        parentOnOtherPost.setPost(otherPost);

        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(currentUserProvider.getCurrentUser()).thenReturn(author);
        when(postCommentRepository.findByUuid(parentUuid)).thenReturn(Optional.of(parentOnOtherPost));

        assertThatThrownBy(() -> postCommentService.create(postUuid,
                new CommentCreateRequest("reply", parentUuid, null)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.COMMENT_NOT_FOUND);
    }

    @Test
    void create_throwsReplyToReplyNotAllowed_whenParentAlreadyHasParent() {
        UUID topLevelUuid = UUID.randomUUID();
        UUID replyUuid = UUID.randomUUID();
        PostCommentEntity topLevel = comment("comment goc");
        topLevel.setUuid(topLevelUuid);
        PostCommentEntity existingReply = comment("reply da co");
        existingReply.setUuid(replyUuid);
        existingReply.setParentComment(topLevel);

        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(currentUserProvider.getCurrentUser()).thenReturn(author);
        when(postCommentRepository.findByUuid(replyUuid)).thenReturn(Optional.of(existingReply));

        assertThatThrownBy(() -> postCommentService.create(postUuid,
                new CommentCreateRequest("reply vao reply", replyUuid, null)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.REPLY_TO_REPLY_NOT_ALLOWED);

        verify(postCommentRepository, never()).save(any());
    }

    @Test
    void list_staysFlatAndAscending_regardlessOfReplies() {
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        PostCommentEntity topLevel = comment("comment goc");
        PostCommentEntity reply = comment("reply");
        reply.setParentComment(topLevel);
        when(postCommentRepository.findByPost_IdOrderByCreatedAtAsc(50L)).thenReturn(List.of(topLevel, reply));
        when(reactionService.summarizeForComments(anyList())).thenReturn(Map.of());

        List<CommentResponse> result = postCommentService.list(postUuid);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).parentCommentUuid()).isNull();
        assertThat(result.get(1).parentCommentUuid()).isEqualTo(topLevel.getUuid());
    }

    @Test
    void create_resolvesImageUrl_whenImageKeyProvided() throws Exception {
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(currentUserProvider.getCurrentUser()).thenReturn(author);

        software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest presignedGet =
                mock(software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest.class);
        when(presignedGet.url()).thenReturn(new java.net.URL("https://example.com/comment-image"));
        when(s3Presigner.presignGetObject(any(software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest.class)))
                .thenReturn(presignedGet);

        CommentResponse response = postCommentService.create(postUuid,
                new CommentCreateRequest("binh luan co anh", null, "discussion/some-uuid/image-key"));

        assertThat(response.imageUrl()).isEqualTo("https://example.com/comment-image");
    }

    @Test
    void create_imageUrlIsNull_whenNoImageKeyProvided() {
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(currentUserProvider.getCurrentUser()).thenReturn(author);

        CommentResponse response = postCommentService.create(postUuid,
                new CommentCreateRequest("binh luan khong anh", null, null));

        assertThat(response.imageUrl()).isNull();
        verifyNoInteractions(s3Presigner);
    }

    private PostCommentEntity comment(String content) {
        PostCommentEntity c = new PostCommentEntity();
        c.setId(1L);
        c.setUuid(UUID.randomUUID());
        c.setPost(post);
        c.setAuthor(author);
        c.setContent(content);
        return c;
    }
}

package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.response.NotificationResponse;
import com.ThanhT.Final_project.dto.response.UnreadCountResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import com.ThanhT.Final_project.entities.discussion.PostCommentEntity;
import com.ThanhT.Final_project.entities.notification.NotificationEntity;
import com.ThanhT.Final_project.enums.NotificationType;
import com.ThanhT.Final_project.enums.PostStatus;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import com.ThanhT.Final_project.repositories.discussion.PostCommentRepository;
import com.ThanhT.Final_project.repositories.notification.NotificationRepository;
import com.ThanhT.Final_project.service.implementation.NotificationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    NotificationRepository notificationRepository;
    @Mock
    PostCommentRepository postCommentRepository;
    @Mock
    UserRepository userRepository;
    @Mock
    CurrentUserProvider currentUserProvider;
    @Mock
    SimpMessagingTemplate messagingTemplate;

    NotificationServiceImpl notificationService;

    UserEntity instructor;
    UserEntity postAuthor;
    UserEntity priorCommenter;
    CourseEntity course;
    CoursePostEntity post;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationServiceImpl(
                notificationRepository, postCommentRepository, userRepository, currentUserProvider, messagingTemplate
        );

        instructor = new UserEntity();
        instructor.setId(1L);
        instructor.setUuid(UUID.randomUUID());

        postAuthor = new UserEntity();
        postAuthor.setId(2L);
        postAuthor.setUuid(UUID.randomUUID());

        priorCommenter = new UserEntity();
        priorCommenter.setId(3L);
        priorCommenter.setUuid(UUID.randomUUID());

        course = new CourseEntity();
        course.setId(10L);
        course.setUuid(UUID.randomUUID());
        course.setTitle("Java co ban");
        course.setInstructor(instructor);

        post = new CoursePostEntity();
        post.setId(100L);
        post.setUuid(UUID.randomUUID());
        post.setCourse(course);
        post.setAuthor(postAuthor);
        post.setContent("noi dung bai");
        post.setIsUrgent(false);
    }

    @Test
    void notifyNewPost_pushesToInstructor_whenAuthorIsNotInstructor() {
        notificationService.notifyNewPost(post);

        ArgumentCaptor<NotificationEntity> captor = ArgumentCaptor.forClass(NotificationEntity.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getRecipient()).isEqualTo(instructor);
        assertThat(captor.getValue().getType()).isEqualTo(NotificationType.NEW_POST);
        verify(messagingTemplate).convertAndSend(
                eq("/topic/user.%s.notifications".formatted(instructor.getUuid())), any(Object.class));
    }

    @Test
    void notifyNewPost_doesNothing_whenAuthorIsTheInstructor() {
        post.setAuthor(instructor);

        notificationService.notifyNewPost(post);

        verifyNoInteractions(notificationRepository, messagingTemplate);
    }

    @Test
    void notifyCheer_pushesCheerType_withNullPostUuid_andNoAssociatedPost() {
        com.ThanhT.Final_project.entities.course.CourseCheerEntity cheer = new com.ThanhT.Final_project.entities.course.CourseCheerEntity();
        cheer.setCourse(course);
        cheer.setInstructor(instructor);
        cheer.setMessage("Keep going! 💪");

        notificationService.notifyCheer(priorCommenter, cheer);

        ArgumentCaptor<NotificationEntity> captor = ArgumentCaptor.forClass(NotificationEntity.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(NotificationType.CHEER);
        assertThat(captor.getValue().getRecipient()).isEqualTo(priorCommenter);
        assertThat(captor.getValue().getPost()).isNull();
        verify(messagingTemplate).convertAndSend(
                eq("/topic/user.%s.notifications".formatted(priorCommenter.getUuid())), any(Object.class));
    }

    @Test
    void notifyNewPost_pushesPostFlaggedType_whenPostIsRejectedByModeration() {
        post.setStatus(PostStatus.REJECTED);

        notificationService.notifyNewPost(post);

        ArgumentCaptor<NotificationEntity> captor = ArgumentCaptor.forClass(NotificationEntity.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(NotificationType.POST_FLAGGED);
    }

    @Test
    void notifyNewComment_notifiesInstructorPostAuthorAndPriorCommenters_excludingNewCommentAuthor() {
        PostCommentEntity newComment = new PostCommentEntity();
        newComment.setId(500L);
        newComment.setUuid(UUID.randomUUID());
        newComment.setPost(post);
        newComment.setAuthor(priorCommenter);
        newComment.setContent("binh luan moi");

        when(postCommentRepository.findDistinctAuthorIdsByPost_Id(100L))
                .thenReturn(List.of(priorCommenter.getId(), postAuthor.getId()));
        when(userRepository.findAllById(any())).thenReturn(List.of(instructor, postAuthor));

        notificationService.notifyNewComment(newComment);

        verify(notificationRepository, times(2)).save(any(NotificationEntity.class));
        verify(messagingTemplate).convertAndSend(
                eq("/topic/user.%s.notifications".formatted(instructor.getUuid())), any(Object.class));
        verify(messagingTemplate).convertAndSend(
                eq("/topic/user.%s.notifications".formatted(postAuthor.getUuid())), any(Object.class));
        verify(messagingTemplate, never()).convertAndSend(
                eq("/topic/user.%s.notifications".formatted(priorCommenter.getUuid())), any(Object.class));
    }

    @Test
    void listMine_returnsMappedResponses_forCurrentUser() {
        when(currentUserProvider.getCurrentUser()).thenReturn(postAuthor);
        NotificationEntity n = notification(postAuthor);
        when(notificationRepository.findByRecipient_IdOrderByCreatedAtDesc(eq(2L), any()))
                .thenReturn(List.of(n));

        List<NotificationResponse> result = notificationService.listMine(50);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).uuid()).isEqualTo(n.getUuid());
        assertThat(result.get(0).courseTitle()).isEqualTo("Java co ban");
    }

    @Test
    void unreadCount_returnsCountFromRepository() {
        when(currentUserProvider.getCurrentUser()).thenReturn(postAuthor);
        when(notificationRepository.countByRecipient_IdAndReadAtIsNull(2L)).thenReturn(5L);

        UnreadCountResponse response = notificationService.unreadCount();

        assertThat(response.count()).isEqualTo(5L);
    }

    @Test
    void markRead_setsReadAt_whenNotificationBelongsToCurrentUser() {
        when(currentUserProvider.getCurrentUser()).thenReturn(postAuthor);
        NotificationEntity n = notification(postAuthor);
        when(notificationRepository.findByUuidAndRecipient_Id(n.getUuid(), 2L)).thenReturn(Optional.of(n));

        notificationService.markRead(n.getUuid());

        assertThat(n.getReadAt()).isNotNull();
        verify(notificationRepository).save(n);
    }

    @Test
    void markRead_throws_whenNotificationDoesNotBelongToCurrentUser() {
        when(currentUserProvider.getCurrentUser()).thenReturn(postAuthor);
        UUID foreignUuid = UUID.randomUUID();
        when(notificationRepository.findByUuidAndRecipient_Id(foreignUuid, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.markRead(foreignUuid))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.NOTIFICATION_NOT_FOUND);
    }

    @Test
    void markAllRead_setsReadAt_onEveryUnreadNotification() {
        when(currentUserProvider.getCurrentUser()).thenReturn(postAuthor);
        NotificationEntity n1 = notification(postAuthor);
        NotificationEntity n2 = notification(postAuthor);
        when(notificationRepository.findByRecipient_IdAndReadAtIsNull(2L)).thenReturn(List.of(n1, n2));

        notificationService.markAllRead();

        assertThat(n1.getReadAt()).isNotNull();
        assertThat(n2.getReadAt()).isNotNull();
        verify(notificationRepository).saveAll(List.of(n1, n2));
    }

    private NotificationEntity notification(UserEntity recipient) {
        NotificationEntity n = new NotificationEntity();
        n.setUuid(UUID.randomUUID());
        n.setRecipient(recipient);
        n.setType(NotificationType.NEW_COMMENT);
        n.setCourse(course);
        n.setPost(post);
        n.setTriggeredBy(priorCommenter);
        n.setPreviewText("preview");
        n.setIsUrgent(false);
        return n;
    }
}

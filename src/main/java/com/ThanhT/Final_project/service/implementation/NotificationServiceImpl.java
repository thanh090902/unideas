package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.response.NotificationEventMessage;
import com.ThanhT.Final_project.dto.response.NotificationResponse;
import com.ThanhT.Final_project.dto.response.UnreadCountResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseCheerEntity;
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
import com.ThanhT.Final_project.service.interfaces.NotificationService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class NotificationServiceImpl implements NotificationService {

    NotificationRepository notificationRepository;
    PostCommentRepository postCommentRepository;
    UserRepository userRepository;
    CurrentUserProvider currentUserProvider;
    SimpMessagingTemplate messagingTemplate;

    private static final int PREVIEW_LENGTH = 140;

    // ================= NEW POST (notify the instructor only - the first post of a thread, no one has "joined" yet) =================
    // A post rejected by AI moderation (REJECTED) is reported with its own notification type (POST_FLAGGED) instead of
    // a regular "new post", so the instructor can immediately tell it needs moderation rather than just being a new post.
    @Override
    @Transactional
    public void notifyNewPost(CoursePostEntity post) {
        UserEntity instructor = post.getCourse().getInstructor();
        if (instructor.getId().equals(post.getAuthor().getId())) return; // instructor posted it themselves - don't notify yourself

        NotificationType type = post.getStatus() == PostStatus.REJECTED ? NotificationType.POST_FLAGGED : NotificationType.NEW_POST;
        createAndPush(instructor, type, post.getCourse(), post, post.getAuthor(), post.getContent(), post.getIsUrgent());
    }

    // ================= NEW COMMENT (instructor always receives it + anyone who has participated in this thread) =================
    @Override
    @Transactional
    public void notifyNewComment(PostCommentEntity comment) {
        CoursePostEntity post = comment.getPost();
        UserEntity instructor = post.getCourse().getInstructor();

        Set<Long> recipientIds = new LinkedHashSet<>();
        recipientIds.add(instructor.getId());
        recipientIds.add(post.getAuthor().getId());
        recipientIds.addAll(postCommentRepository.findDistinctAuthorIdsByPost_Id(post.getId()));
        recipientIds.remove(comment.getAuthor().getId()); // don't notify the person who just commented

        for (UserEntity recipient : userRepository.findAllById(recipientIds)) {
            createAndPush(recipient, NotificationType.NEW_COMMENT, post.getCourse(), post, comment.getAuthor(), comment.getContent(), false);
        }
    }

    // ================= CHEER (not tied to a specific post - cheering the whole course, see CheerServiceImpl) =================
    @Override
    @Transactional
    public void notifyCheer(UserEntity student, CourseCheerEntity cheer) {
        createAndPush(student, NotificationType.CHEER, cheer.getCourse(), null, cheer.getInstructor(), cheer.getMessage(), false);
    }

    @Override
    @Transactional
    public List<NotificationResponse> listMine(int limit) {
        UserEntity currentUser = currentUserProvider.getCurrentUser();
        return notificationRepository.findByRecipient_IdOrderByCreatedAtDesc(currentUser.getId(), PageRequest.of(0, limit))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public UnreadCountResponse unreadCount() {
        UserEntity currentUser = currentUserProvider.getCurrentUser();
        return new UnreadCountResponse(notificationRepository.countByRecipient_IdAndReadAtIsNull(currentUser.getId()));
    }

    @Override
    @Transactional
    public void markRead(UUID notificationUuid) {
        UserEntity currentUser = currentUserProvider.getCurrentUser();
        NotificationEntity notification = notificationRepository.findByUuidAndRecipient_Id(notificationUuid, currentUser.getId())
                .orElseThrow(() -> new AppException(ErrorCode.NOTIFICATION_NOT_FOUND));

        if (notification.getReadAt() == null) {
            notification.setReadAt(LocalDateTime.now());
            notificationRepository.save(notification);
        }
    }

    @Override
    @Transactional
    public void markAllRead() {
        UserEntity currentUser = currentUserProvider.getCurrentUser();
        List<NotificationEntity> unread = notificationRepository.findByRecipient_IdAndReadAtIsNull(currentUser.getId());
        LocalDateTime now = LocalDateTime.now();
        unread.forEach(n -> n.setReadAt(now));
        notificationRepository.saveAll(unread);
    }

    // ================= HELPER =================

    private void createAndPush(UserEntity recipient, NotificationType type, CourseEntity course, CoursePostEntity post,
                                UserEntity triggeredBy, String content, boolean isUrgent) {
        NotificationEntity notification = new NotificationEntity();
        notification.setRecipient(recipient);
        notification.setType(type);
        notification.setCourse(course);
        notification.setPost(post);
        notification.setTriggeredBy(triggeredBy);
        notification.setPreviewText(preview(content));
        notification.setIsUrgent(isUrgent);
        notificationRepository.save(notification);

        NotificationEventMessage message = new NotificationEventMessage(
                notification.getUuid(), type, isUrgent, notification.getPreviewText(),
                course.getUuid(), course.getTitle(), post != null ? post.getUuid() : null
        );
        messagingTemplate.convertAndSend("/topic/user.%s.notifications".formatted(recipient.getUuid()), message);
    }

    private String preview(String content) {
        return content.length() > PREVIEW_LENGTH ? content.substring(0, PREVIEW_LENGTH) + "..." : content;
    }

    private NotificationResponse toResponse(NotificationEntity n) {
        return new NotificationResponse(
                n.getUuid(), n.getType(), n.getIsUrgent(), n.getPreviewText(),
                n.getCourse().getUuid(), n.getCourse().getTitle(), n.getPost() != null ? n.getPost().getUuid() : null,
                n.getTriggeredBy().getFullName(), n.getCreatedAt(), n.getReadAt()
        );
    }
}

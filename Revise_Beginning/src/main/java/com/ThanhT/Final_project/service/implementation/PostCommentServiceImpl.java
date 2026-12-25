package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.CommentCreateRequest;
import com.ThanhT.Final_project.dto.response.CommentResponse;
import com.ThanhT.Final_project.dto.response.DiscussionEventMessage;
import com.ThanhT.Final_project.dto.response.ReactionSummaryResponse;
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
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.service.interfaces.NotificationService;
import com.ThanhT.Final_project.service.interfaces.PostCommentService;
import com.ThanhT.Final_project.service.interfaces.ReactionService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PostCommentServiceImpl implements PostCommentService {

    CoursePostRepository coursePostRepository;
    PostCommentRepository postCommentRepository;
    EnrollmentRepository enrollmentRepository;
    CommentMapper commentMapper;
    CurrentUserProvider currentUserProvider;
    ReactionService reactionService;
    SimpMessagingTemplate messagingTemplate;
    NotificationService notificationService;

    private static final ReactionSummaryResponse EMPTY_REACTIONS = new ReactionSummaryResponse(0, Map.of(), null);

    // ================= CREATE =================
    @Override
    @Transactional
    public CommentResponse create(UUID postUuid, CommentCreateRequest request) {

        CoursePostEntity post = findPost(postUuid);
        UserEntity currentUser = currentUserProvider.getCurrentUser();
        assertCanAccessDiscussion(post.getCourse(), currentUser);

        PostCommentEntity comment = new PostCommentEntity();
        comment.setPost(post);
        comment.setAuthor(currentUser);
        comment.setContent(request.content());

        if (request.parentCommentUuid() != null) {
            PostCommentEntity parent = postCommentRepository.findByUuid(request.parentCommentUuid())
                    .orElseThrow(() -> new AppException(ErrorCode.COMMENT_NOT_FOUND));
            if (!parent.getPost().getId().equals(post.getId())) {
                throw new AppException(ErrorCode.COMMENT_NOT_FOUND);
            }
            if (parent.getParentComment() != null) {
                // Chi cho reply vao comment top-level - reply-vao-reply bi tu choi ngay o server,
                // khong chi an di tren UI (dung 1 cap, xem Module 05).
                throw new AppException(ErrorCode.REPLY_TO_REPLY_NOT_ALLOWED);
            }
            comment.setParentComment(parent);
        }

        postCommentRepository.save(comment);

        messagingTemplate.convertAndSend(
                "/topic/course.%s.discussion".formatted(post.getCourse().getUuid()),
                new DiscussionEventMessage(DiscussionEventMessage.COMMENT_CREATED, post.getUuid(), comment.getUuid())
        );
        notificationService.notifyNewComment(comment);

        // Comment moi tao chac chan chua co reaction nao - khoi can truy van.
        return commentMapper.toResponse(comment, EMPTY_REACTIONS);
    }

    // ================= LIST =================
    @Override
    @Transactional
    public List<CommentResponse> list(UUID postUuid) {
        CoursePostEntity post = findPost(postUuid);
        assertCanAccessDiscussion(post.getCourse(), currentUserProvider.getCurrentUser());
        List<PostCommentEntity> comments = postCommentRepository.findByPost_IdOrderByCreatedAtAsc(post.getId());

        Map<Long, ReactionSummaryResponse> reactionsByCommentId = reactionService.summarizeForComments(
                comments.stream().map(PostCommentEntity::getId).toList());

        return comments.stream()
                .map(comment -> commentMapper.toResponse(comment, reactionsByCommentId.get(comment.getId())))
                .toList();
    }

    private CoursePostEntity findPost(UUID postUuid) {
        return coursePostRepository.findByUuid(postUuid)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));
    }

    // Giong het dieu kien trong CoursePostServiceImpl/StompAuthChannelInterceptor - khong lech
    // luat giua cac duong truy cap discussion (REST post, REST comment, WebSocket).
    private void assertCanAccessDiscussion(CourseEntity course, UserEntity currentUser) {
        boolean allowed = currentUser.getRole() == UserRole.ADMIN
                || course.getInstructor().getId().equals(currentUser.getId())
                || enrollmentRepository.existsByUserIdAndCourseId(currentUser.getId(), course.getId());
        if (!allowed) {
            throw new AppException(ErrorCode.DISCUSSION_ACCESS_DENIED);
        }
    }
}

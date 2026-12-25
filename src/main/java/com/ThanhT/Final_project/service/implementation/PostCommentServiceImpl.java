package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.CommentCreateRequest;
import com.ThanhT.Final_project.dto.response.CommentResponse;
import com.ThanhT.Final_project.dto.response.DiscussionEventMessage;
import com.ThanhT.Final_project.dto.response.ReactionSummaryResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import com.ThanhT.Final_project.entities.discussion.PostCommentEntity;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.CommentMapper;
import com.ThanhT.Final_project.repositories.discussion.CoursePostRepository;
import com.ThanhT.Final_project.repositories.discussion.PostCommentRepository;
import com.ThanhT.Final_project.service.interfaces.NotificationService;
import com.ThanhT.Final_project.service.interfaces.PostCommentService;
import com.ThanhT.Final_project.service.interfaces.ReactionService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PostCommentServiceImpl implements PostCommentService {

    CoursePostRepository coursePostRepository;
    PostCommentRepository postCommentRepository;
    CommentMapper commentMapper;
    CurrentUserProvider currentUserProvider;
    ReactionService reactionService;
    SimpMessagingTemplate messagingTemplate;
    NotificationService notificationService;
    S3Presigner s3Presigner;

    private static final ReactionSummaryResponse EMPTY_REACTIONS = new ReactionSummaryResponse(0, Map.of(), null);

    @Value("${app.aws.s3.bucket}")
    @NonFinal
    String bucket;

    @Value("${app.aws.s3.presign-get-ttl-minutes}")
    @NonFinal
    long presignGetTtlMinutes;

    // ================= CREATE =================
    @Override
    @Transactional
    public CommentResponse create(UUID postUuid, CommentCreateRequest request) {

        CoursePostEntity post = findPost(postUuid);
        UserEntity currentUser = currentUserProvider.getCurrentUser();

        PostCommentEntity comment = new PostCommentEntity();
        comment.setPost(post);
        comment.setAuthor(currentUser);
        comment.setContent(request.content());
        comment.setImageKey(request.imageKey());

        if (request.parentCommentUuid() != null) {
            PostCommentEntity parent = postCommentRepository.findByUuid(request.parentCommentUuid())
                    .orElseThrow(() -> new AppException(ErrorCode.COMMENT_NOT_FOUND));
            if (!parent.getPost().getId().equals(post.getId())) {
                throw new AppException(ErrorCode.COMMENT_NOT_FOUND);
            }
            if (parent.getParentComment() != null) {
                // Only allow replying to a top-level comment - reply-to-reply is rejected right at the server,
                // not just hidden in the UI (one level deep only, see Module 05).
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

        // A newly created comment definitely has no reactions yet - no need to query.
        return commentMapper.toResponse(comment, EMPTY_REACTIONS, resolveImageUrl(comment.getImageKey()));
    }

    // ================= LIST =================
    @Override
    @Transactional
    public List<CommentResponse> list(UUID postUuid) {
        CoursePostEntity post = findPost(postUuid);
        List<PostCommentEntity> comments = postCommentRepository.findByPost_IdOrderByCreatedAtAsc(post.getId());

        Map<Long, ReactionSummaryResponse> reactionsByCommentId = reactionService.summarizeForComments(
                comments.stream().map(PostCommentEntity::getId).toList());

        return comments.stream()
                .map(comment -> commentMapper.toResponse(
                        comment, reactionsByCommentId.get(comment.getId()), resolveImageUrl(comment.getImageKey())))
                .toList();
    }

    private CoursePostEntity findPost(UUID postUuid) {
        return coursePostRepository.findByUuid(postUuid)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));
    }

    private String resolveImageUrl(String imageKey) {
        if (imageKey == null) return null;

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(presignGetTtlMinutes))
                .getObjectRequest(GetObjectRequest.builder().bucket(bucket).key(imageKey).build())
                .build();

        return s3Presigner.presignGetObject(presignRequest).url().toString();
    }
}

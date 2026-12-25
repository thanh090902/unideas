package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.AttachmentPresignRequest;
import com.ThanhT.Final_project.dto.request.PostCreateRequest;
import com.ThanhT.Final_project.dto.request.PostModerateRequest;
import com.ThanhT.Final_project.dto.response.AttachmentPresignResponse;
import com.ThanhT.Final_project.dto.response.DiscussionEventMessage;
import com.ThanhT.Final_project.dto.response.PostResponse;
import com.ThanhT.Final_project.dto.response.ReactionSummaryResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import com.ThanhT.Final_project.entities.discussion.PostCommentEntity;
import com.ThanhT.Final_project.entities.urgency.UrgencyEscalationEntity;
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
import com.ThanhT.Final_project.service.interfaces.AiModerationService;
import com.ThanhT.Final_project.service.interfaces.CoursePostService;
import com.ThanhT.Final_project.service.interfaces.NotificationService;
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
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CoursePostServiceImpl implements CoursePostService {

    CourseRepository courseRepository;
    CoursePostRepository coursePostRepository;
    PostCommentRepository postCommentRepository;
    UrgencyEscalationRepository urgencyEscalationRepository;
    AiModerationService aiModerationService;
    UrgencyEventProducer urgencyEventProducer;
    PostMapper postMapper;
    CurrentUserProvider currentUserProvider;
    ReactionService reactionService;
    SimpMessagingTemplate messagingTemplate;
    NotificationService notificationService;
    S3Presigner s3Presigner;

    private static final ReactionSummaryResponse EMPTY_REACTIONS = new ReactionSummaryResponse(0, Map.of(), null);

    @Value("${app.urgency.sla-minutes}")
    @NonFinal
    int slaMinutes;

    @Value("${app.aws.s3.bucket}")
    @NonFinal
    String bucket;

    @Value("${app.aws.s3.presign-put-ttl-minutes}")
    @NonFinal
    long presignPutTtlMinutes;

    @Value("${app.aws.s3.presign-get-ttl-minutes}")
    @NonFinal
    long presignGetTtlMinutes;

    // ================= CREATE =================
    @Override
    @Transactional
    public PostResponse create(UUID courseUuid, PostCreateRequest request) {

        CourseEntity course = findCourse(courseUuid);
        UserEntity currentUser = currentUserProvider.getCurrentUser();

        // Call the AI service SYNCHRONOUSLY before saving - in line with the spec's intent that the
        // backend calls the AI moderate + detect-urgency service synchronously before saving the final
        // post status (unlike Module 08, which processes asynchronously via MQ); here the result is
        // needed IMMEDIATELY to decide the status shown to the person who created the post.
        var moderation = aiModerationService.moderate(request.content());
        var urgency = aiModerationService.detectUrgency(request.content());

        CoursePostEntity post = new CoursePostEntity();
        post.setCourse(course);
        post.setAuthor(currentUser);
        post.setContent(request.content());
        post.setStatus(moderation.approved() ? PostStatus.APPROVED : PostStatus.REJECTED);
        post.setIsUrgent(urgency.urgent());
        post.setImageKey(request.imageKey());
        coursePostRepository.save(post);

        if (urgency.urgent()) {
            UrgencyEscalationEntity escalation = new UrgencyEscalationEntity();
            escalation.setPost(post);
            escalation.setInstructor(course.getInstructor());
            escalation.setSlaMinutes(slaMinutes);
            urgencyEscalationRepository.save(escalation);

            urgencyEventProducer.publishUrgentDetected(escalation.getId());
        }

        publishDiscussionEvent(course.getUuid(), DiscussionEventMessage.POST_CREATED, post.getUuid(), null);
        notificationService.notifyNewPost(post);

        // A newly created post definitely has no reactions/comments yet - no need to query, just assign 0/empty directly.
        return postMapper.toResponse(post, EMPTY_REACTIONS, resolveImageUrl(post.getImageKey()), 0L);
    }

    // ================= LIST (students see APPROVED only, instructor/admin see everything) =================
    @Override
    @Transactional
    public List<PostResponse> list(UUID courseUuid) {

        CourseEntity course = findCourse(courseUuid);
        UserEntity currentUser = currentUserProvider.getCurrentUser();

        boolean canSeeAll = course.getInstructor().getId().equals(currentUser.getId())
                || currentUser.getRole() == UserRole.ADMIN;

        var posts = canSeeAll
                ? coursePostRepository.findByCourse_IdOrderByCreatedAtDesc(course.getId())
                : coursePostRepository.findByCourse_IdAndStatusOrderByCreatedAtDesc(course.getId(), PostStatus.APPROVED);

        List<Long> postIds = posts.stream().map(CoursePostEntity::getId).toList();

        Map<Long, ReactionSummaryResponse> reactionsByPostId = reactionService.summarizeForPosts(postIds);

        // Same batching approach as reactionService above - 1 query for the whole list, then grouped by
        // postId in memory, to avoid N+1 (see PostCommentRepository.findByPost_IdIn).
        Map<Long, Long> commentCountByPostId = postCommentRepository.findByPost_IdIn(postIds).stream()
                .collect(Collectors.groupingBy(c -> c.getPost().getId(), Collectors.counting()));

        return posts.stream()
                .map(post -> postMapper.toResponse(
                        post,
                        reactionsByPostId.get(post.getId()),
                        resolveImageUrl(post.getImageKey()),
                        commentCountByPostId.getOrDefault(post.getId(), 0L)))
                .toList();
    }

    // ================= MODERATE (override the AI's decision) =================
    @Override
    @Transactional
    public PostResponse moderate(UUID postUuid, PostModerateRequest request) {

        CoursePostEntity post = coursePostRepository.findByUuid(postUuid)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));

        UserEntity currentUser = currentUserProvider.getCurrentUser();
        boolean allowed = post.getCourse().getInstructor().getId().equals(currentUser.getId())
                || currentUser.getRole() == UserRole.ADMIN;
        if (!allowed) {
            throw new AppException(ErrorCode.POST_MODERATE_NOT_ALLOWED);
        }

        post.setStatus(request.decision() == PostModerateRequest.ModerationDecision.APPROVE
                ? PostStatus.APPROVED : PostStatus.REJECTED);
        coursePostRepository.save(post);

        publishDiscussionEvent(post.getCourse().getUuid(), DiscussionEventMessage.POST_MODERATED, post.getUuid(), null);

        ReactionSummaryResponse reactions = reactionService.summarizeForPosts(List.of(post.getId())).get(post.getId());
        long commentCount = postCommentRepository.findByPost_IdOrderByCreatedAtAsc(post.getId()).size();
        return postMapper.toResponse(post, reactions, resolveImageUrl(post.getImageKey()), commentCount);
    }

    // ================= ATTACHMENT: PRESIGN UPLOAD (shared by both post + comment) =================
    @Override
    public AttachmentPresignResponse presignAttachment(AttachmentPresignRequest request) {

        if (request.contentType() == null || !request.contentType().startsWith("image/")) {
            throw new AppException(ErrorCode.INVALID_ATTACHMENT_TYPE);
        }

        UserEntity currentUser = currentUserProvider.getCurrentUser();
        String key = "discussion/%s/%s".formatted(currentUser.getUuid(), UUID.randomUUID());

        return new AttachmentPresignResponse(key, presignPut(key));
    }

    // ================= HELPER =================

    private CourseEntity findCourse(UUID courseUuid) {
        return courseRepository.findByUuid(courseUuid)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
    }

    private void publishDiscussionEvent(UUID courseUuid, String type, UUID postUuid, UUID commentUuid) {
        messagingTemplate.convertAndSend(
                "/topic/course.%s.discussion".formatted(courseUuid),
                new DiscussionEventMessage(type, postUuid, commentUuid)
        );
    }

    private String resolveImageUrl(String imageKey) {
        return imageKey == null ? null : presignGet(imageKey);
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
}

package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.PostCreateRequest;
import com.ThanhT.Final_project.dto.request.PostModerateRequest;
import com.ThanhT.Final_project.dto.response.DiscussionEventMessage;
import com.ThanhT.Final_project.dto.response.PostResponse;
import com.ThanhT.Final_project.dto.response.ReactionSummaryResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import com.ThanhT.Final_project.entities.urgency.UrgencyEscalationEntity;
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

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CoursePostServiceImpl implements CoursePostService {

    CourseRepository courseRepository;
    CoursePostRepository coursePostRepository;
    UrgencyEscalationRepository urgencyEscalationRepository;
    EnrollmentRepository enrollmentRepository;
    AiModerationService aiModerationService;
    UrgencyEventProducer urgencyEventProducer;
    PostMapper postMapper;
    CurrentUserProvider currentUserProvider;
    ReactionService reactionService;
    SimpMessagingTemplate messagingTemplate;
    NotificationService notificationService;

    private static final ReactionSummaryResponse EMPTY_REACTIONS = new ReactionSummaryResponse(0, Map.of(), null);

    @Value("${app.urgency.sla-minutes}")
    @NonFinal
    int slaMinutes;

    // ================= CREATE =================
    @Override
    @Transactional
    public PostResponse create(UUID courseUuid, PostCreateRequest request) {

        CourseEntity course = findCourse(courseUuid);
        UserEntity currentUser = currentUserProvider.getCurrentUser();
        assertCanAccessDiscussion(course, currentUser);

        // Goi AI DONG BO truoc khi luu - can ket qua NGAY de quyet dinh status hien thi cho nguoi
        // dang bai, khac voi cac luong xu ly bat dong bo qua MQ (vd mint chung chi o Day 4C).
        var moderation = aiModerationService.moderate(request.content());
        var urgency = aiModerationService.detectUrgency(request.content());

        CoursePostEntity post = new CoursePostEntity();
        post.setCourse(course);
        post.setAuthor(currentUser);
        post.setContent(request.content());
        post.setStatus(moderation.approved() ? PostStatus.APPROVED : PostStatus.REJECTED);
        post.setIsUrgent(urgency.urgent());
        coursePostRepository.save(post);

        // Bai urgent tao escalation + bao giang vien qua RabbitMQ -> WebSocket/STOMP (xem Day 5B:
        // UrgentNotificationListener) + dong ho SLA email neu khong ai acknowledge kip.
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

        // Bai moi tao chac chan chua co reaction nao - khoi can truy van, gan thang summary rong.
        return postMapper.toResponse(post, EMPTY_REACTIONS);
    }

    // ================= LIST (student thay APPROVED, instructor/admin thay tat ca) =================
    @Override
    @Transactional
    public List<PostResponse> list(UUID courseUuid) {

        CourseEntity course = findCourse(courseUuid);
        UserEntity currentUser = currentUserProvider.getCurrentUser();
        assertCanAccessDiscussion(course, currentUser);

        boolean canSeeAll = course.getInstructor().getId().equals(currentUser.getId())
                || currentUser.getRole() == UserRole.ADMIN;

        var posts = canSeeAll
                ? coursePostRepository.findByCourse_IdOrderByCreatedAtDesc(course.getId())
                : coursePostRepository.findByCourse_IdAndStatusOrderByCreatedAtDesc(course.getId(), PostStatus.APPROVED);

        Map<Long, ReactionSummaryResponse> reactionsByPostId = reactionService.summarizeForPosts(
                posts.stream().map(CoursePostEntity::getId).toList());

        return posts.stream()
                .map(post -> postMapper.toResponse(post, reactionsByPostId.get(post.getId())))
                .toList();
    }

    // ================= MODERATE (override quyet dinh cua AI) =================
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
        return postMapper.toResponse(post, reactions);
    }

    // ================= HELPER =================

    private CourseEntity findCourse(UUID courseUuid) {
        return courseRepository.findByUuid(courseUuid)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
    }

    // Enrolled-or-owner-or-admin - cung dieu kien voi StompAuthChannelInterceptor dung de cho phep
    // subscribe topic discussion cua khoa hoc nay, tranh lech luat giua REST va WebSocket.
    private void assertCanAccessDiscussion(CourseEntity course, UserEntity currentUser) {
        boolean allowed = currentUser.getRole() == UserRole.ADMIN
                || course.getInstructor().getId().equals(currentUser.getId())
                || enrollmentRepository.existsByUserIdAndCourseId(currentUser.getId(), course.getId());
        if (!allowed) {
            throw new AppException(ErrorCode.DISCUSSION_ACCESS_DENIED);
        }
    }

    private void publishDiscussionEvent(UUID courseUuid, String type, UUID postUuid, UUID commentUuid) {
        messagingTemplate.convertAndSend(
                "/topic/course.%s.discussion".formatted(courseUuid),
                new DiscussionEventMessage(type, postUuid, commentUuid)
        );
    }
}

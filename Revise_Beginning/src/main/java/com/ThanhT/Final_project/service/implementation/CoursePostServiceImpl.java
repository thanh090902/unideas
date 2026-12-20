package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.PostCreateRequest;
import com.ThanhT.Final_project.dto.request.PostModerateRequest;
import com.ThanhT.Final_project.dto.response.PostResponse;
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
import com.ThanhT.Final_project.repositories.urgency.UrgencyEscalationRepository;
import com.ThanhT.Final_project.service.interfaces.AiModerationService;
import com.ThanhT.Final_project.service.interfaces.CoursePostService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CoursePostServiceImpl implements CoursePostService {

    CourseRepository courseRepository;
    CoursePostRepository coursePostRepository;
    UrgencyEscalationRepository urgencyEscalationRepository;
    AiModerationService aiModerationService;
    UrgencyEventProducer urgencyEventProducer;
    PostMapper postMapper;
    CurrentUserProvider currentUserProvider;

    @Value("${app.urgency.sla-minutes}")
    @NonFinal
    int slaMinutes;

    // ================= CREATE =================
    @Override
    @Transactional
    public PostResponse create(UUID courseUuid, PostCreateRequest request) {

        CourseEntity course = findCourse(courseUuid);
        UserEntity currentUser = currentUserProvider.getCurrentUser();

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

        // Day 5B: bai urgent tao escalation + bao giang vien qua RabbitMQ -> WebSocket/STOMP
        // (xem UrgentNotificationListener) + dong ho SLA email neu khong ai acknowledge kip
        // (xem UrgencyServiceImpl.escalateOverdueAlerts).
        if (urgency.urgent()) {
            UrgencyEscalationEntity escalation = new UrgencyEscalationEntity();
            escalation.setPost(post);
            escalation.setInstructor(course.getInstructor());
            escalation.setSlaMinutes(slaMinutes);
            urgencyEscalationRepository.save(escalation);

            urgencyEventProducer.publishUrgentDetected(escalation.getId());
        }

        return postMapper.toResponse(post);
    }

    // ================= LIST (student thay APPROVED, instructor/admin thay tat ca) =================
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

        return posts.stream().map(postMapper::toResponse).toList();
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

        return postMapper.toResponse(post);
    }

    // ================= HELPER =================

    private CourseEntity findCourse(UUID courseUuid) {
        return courseRepository.findByUuid(courseUuid)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
    }
}

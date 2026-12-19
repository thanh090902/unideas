package com.ThanhT.Final_project.service.implementation;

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
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.discussion.CoursePostRepository;
import com.ThanhT.Final_project.service.interfaces.AiModerationService;
import com.ThanhT.Final_project.service.interfaces.CoursePostService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CoursePostServiceImpl implements CoursePostService {

    CourseRepository courseRepository;
    CoursePostRepository coursePostRepository;
    AiModerationService aiModerationService;
    PostMapper postMapper;
    CurrentUserProvider currentUserProvider;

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

        // TODO (Day 5B): neu urgency.urgent() == true, tao UrgencyEscalationEntity + publish event
        // qua RabbitMQ de bao giang vien real-time (WebSocket/STOMP) + SLA job escalate qua email -
        // chua co UrgencyService/UrgencyEventProducer nao ton tai, tranh tao ha tang goi mot service
        // chua duoc xay (giong cach TODO cua WalletAuthServiceImpl.verifyLink truoc khi co Day 4C).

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

package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.response.UrgencyQueueItemResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.urgency.UrgencyEscalationEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mail.EmailTemplateBuilder;
import com.ThanhT.Final_project.mappers.UrgencyMapper;
import com.ThanhT.Final_project.repositories.urgency.UrgencyEscalationRepository;
import com.ThanhT.Final_project.service.interfaces.UrgencyService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UrgencyServiceImpl implements UrgencyService {

    UrgencyEscalationRepository urgencyEscalationRepository;
    UrgencyMapper urgencyMapper;
    CurrentUserProvider currentUserProvider;
    JavaMailSender mailSender;
    EmailTemplateBuilder emailTemplateBuilder;

    @Value("${app.urgency.mail-from}")
    @NonFinal
    String mailFrom;

    @Value("${app.frontend-base-url}")
    @NonFinal
    String frontendBaseUrl;

    // ================= LIST QUEUE =================
    // Admin thay TOAN BO canh bao he thong; giang vien chi thay canh bao cua khoa hoc minh phu
    // trach (xem UrgencyEscalationEntity.instructor - chup lai giang vien tai thoi diem tao).
    @Override
    @Transactional
    public List<UrgencyQueueItemResponse> listQueue(boolean onlyPending) {

        UserEntity currentUser = currentUserProvider.getCurrentUser();

        List<UrgencyEscalationEntity> escalations = currentUser.getRole() == UserRole.ADMIN
                ? urgencyEscalationRepository.findAll()
                : urgencyEscalationRepository.findByInstructor_IdOrderByNotifiedInstructorAtDesc(currentUser.getId());

        return escalations.stream()
                .filter(e -> !onlyPending || e.getAcknowledgedAt() == null)
                .map(urgencyMapper::toResponse)
                .toList();
    }

    // ================= ACKNOWLEDGE (dung dong ho SLA) =================
    @Override
    @Transactional
    public UrgencyQueueItemResponse acknowledge(UUID escalationUuid) {

        UrgencyEscalationEntity escalation = urgencyEscalationRepository.findByUuid(escalationUuid)
                .orElseThrow(() -> new AppException(ErrorCode.URGENCY_ESCALATION_NOT_FOUND));

        UserEntity currentUser = currentUserProvider.getCurrentUser();
        boolean allowed = escalation.getInstructor().getId().equals(currentUser.getId())
                || currentUser.getRole() == UserRole.ADMIN;
        if (!allowed) {
            throw new AppException(ErrorCode.URGENCY_NOT_OWNER);
        }
        if (escalation.getAcknowledgedAt() != null) {
            throw new AppException(ErrorCode.URGENCY_ALREADY_ACKNOWLEDGED);
        }

        escalation.setAcknowledgedAt(LocalDateTime.now());
        escalation.setAcknowledgedBy(currentUser);
        urgencyEscalationRepository.save(escalation);

        return urgencyMapper.toResponse(escalation);
    }

    // ================= SLA ESCALATION (quet moi phut) =================
    // Amazon MQ khong ho tro delayed-exchange chuan nen khong dung MQ de "hen gio" - quet dinh ky
    // giong het pattern ExamServiceImpl.autoSubmitExpiredAttempts(). sla_minutes luu rieng tung
    // dong nen phai tinh han o tang Java, khong the loc dung bang 1 query (xem repository).
    @Scheduled(fixedRate = 60000)
    @Transactional
    public void escalateOverdueAlerts() {

        List<UrgencyEscalationEntity> candidates = urgencyEscalationRepository
                .findByAcknowledgedAtIsNullAndEscalatedEmailSentAtIsNull();

        LocalDateTime now = LocalDateTime.now();

        for (UrgencyEscalationEntity escalation : candidates) {
            LocalDateTime deadline = escalation.getNotifiedInstructorAt().plusMinutes(escalation.getSlaMinutes());
            if (deadline.isAfter(now)) continue;

            sendEscalationEmail(escalation);
            escalation.setEscalatedEmailSentAt(now);
            urgencyEscalationRepository.save(escalation);
        }
    }

    private void sendEscalationEmail(UrgencyEscalationEntity escalation) {
        try {
            String dashboardUrl = "%s/instructor/urgency".formatted(frontendBaseUrl);
            String body = """
                    <p>Hi %s,</p>
                    <p>A post flagged <strong style="color:#b23a2e;">Urgent</strong> in your course
                    <strong>%s</strong> has not been acknowledged within its %d-minute SLA.</p>
                    <p style="margin:20px 0;padding:16px 20px;background-color:#fbeceb;border-left:3px solid #b23a2e;
                    border-radius:4px;font-size:15px;color:#2b2621;">%s</p>
                    <p>Please review and acknowledge it in the instructor dashboard as soon as possible.</p>"""
                    .formatted(escalation.getInstructor().getFullName(), escalation.getPost().getCourse().getTitle(),
                            escalation.getSlaMinutes(), escalation.getPost().getContent());
            emailTemplateBuilder.send(mailSender, mailFrom, escalation.getInstructor().getEmail(),
                    "[Action needed] Urgent post still unacknowledged — %s".formatted(escalation.getPost().getCourse().getTitle()),
                    "An urgent post needs your attention", body, "Review in dashboard", dashboardUrl);
        } catch (Exception e) {
            // Khong de 1 email loi (vd chua cau hinh SMTP that) lam dung ca vong quet - log lai va
            // tiep tuc, giong tinh than fail-gracefully da dung cho S3/Stripe/Web3 trong du an nay.
            log.error("Could not send SLA escalation email for escalation {}: {}", escalation.getUuid(), e.getMessage());
        }
    }
}

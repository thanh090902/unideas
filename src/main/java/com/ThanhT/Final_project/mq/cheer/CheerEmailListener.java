package com.ThanhT.Final_project.mq.cheer;

import com.ThanhT.Final_project.entities.course.CourseCheerEntity;
import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import com.ThanhT.Final_project.mail.EmailTemplateBuilder;
import com.ThanhT.Final_project.repositories.course.CourseCheerRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class CheerEmailListener {

    private final CourseCheerRepository courseCheerRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final EmailTemplateBuilder emailTemplateBuilder;

    @Value("${app.urgency.mail-from}")
    private String mailFrom;

    @Value("${app.frontend-base-url}")
    private String frontendBaseUrl;

    @RabbitListener(queues = CheerMQConfig.QUEUE_CHEER_EMAIL)
    @Transactional
    public void onCheerSent(CheerSentEvent event) {

        CourseCheerEntity cheer = courseCheerRepository.findById(event.getCheerId()).orElse(null);
        if (cheer == null) return; // the event doesn't match any record - skip instead of crashing the consumer

        // Re-fetch the list of enrolled students AT PROCESSING TIME (not pre-packaged in the event)
        // - same spirit as UrgentDetectedEvent only carrying an id, with the listener querying the
        // latest data itself.
        for (EnrollmentEntity enrollment : enrollmentRepository.findByCourse_Id(cheer.getCourse().getId())) {
            sendCheerEmail(cheer, enrollment);
        }
    }

    private void sendCheerEmail(CourseCheerEntity cheer, EnrollmentEntity enrollment) {
        try {
            String courseUrl = "%s/courses/%s".formatted(frontendBaseUrl, cheer.getCourse().getUuid());
            String body = """
                    <p>Hi %s,</p>
                    <p><strong>%s</strong> just sent you a word of encouragement in
                    <strong>%s</strong>:</p>
                    <p style="margin:20px 0;padding:16px 20px;background-color:#faf3e8;border-left:3px solid #e0984a;
                    border-radius:4px;font-size:17px;">%s</p>
                    <p>Keep up the great work &mdash; your instructor is rooting for you.</p>"""
                    .formatted(enrollment.getUser().getFullName(), cheer.getInstructor().getFullName(),
                            cheer.getCourse().getTitle(), cheer.getMessage());
            emailTemplateBuilder.send(mailFrom, enrollment.getUser().getEmail(),
                    "%s sent you some encouragement".formatted(cheer.getInstructor().getFullName()),
                    "You've got a cheer!", body, "Continue learning", courseUrl);
        } catch (Exception e) {
            // One bad email address (e.g. SMTP not actually configured yet) must not break the whole
            // send loop for the remaining students - log it and continue, same as UrgencyServiceImpl.sendEscalationEmail.
            log.error("Could not send cheer email to user {} for cheer {}: {}",
                    enrollment.getUser().getId(), cheer.getUuid(), e.getMessage());
        }
    }
}

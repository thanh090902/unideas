package com.ThanhT.Final_project.mq.urgency;

import com.ThanhT.Final_project.dto.response.UrgentAlertMessage;
import com.ThanhT.Final_project.entities.urgency.UrgencyEscalationEntity;
import com.ThanhT.Final_project.repositories.urgency.UrgencyEscalationRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UrgentNotificationListener {

    private final UrgencyEscalationRepository urgencyEscalationRepository;
    private final SimpMessagingTemplate simpMessagingTemplate;

    private static final int PREVIEW_LENGTH = 140;

    // KHAC BAN GOC: ban goc 3f56b8a khong co @Transactional o day, nen escalation.getPost() (lazy)
    // ngoai session se nem LazyInitializationException - consumer crash, RabbitMQ requeue vo han.
    // Day sau (b465fd7) chinh tac gia da them dong nay khi lam lai email, nhung pull forward ngay
    // tai Day 5B vi khong co no thi luong canh bao khong chay duoc du tren ly thuyet dung dac ta.
    @RabbitListener(queues = UrgencyMQConfig.QUEUE_URGENT_NOTIFY)
    @Transactional
    public void onUrgentDetected(UrgentDetectedEvent event) {

        UrgencyEscalationEntity escalation = urgencyEscalationRepository.findById(event.getEscalationId()).orElse(null);
        if (escalation == null) return; // event khong khop ban ghi nao - bo qua thay vi crash consumer

        var post = escalation.getPost();
        String preview = post.getContent().length() > PREVIEW_LENGTH
                ? post.getContent().substring(0, PREVIEW_LENGTH) + "..."
                : post.getContent();

        UrgentAlertMessage message = new UrgentAlertMessage(
                escalation.getUuid(),
                post.getCourse().getUuid(),
                post.getCourse().getTitle(),
                preview
        );

        String destination = "/topic/instructor.%s.urgent".formatted(escalation.getInstructor().getUuid());
        simpMessagingTemplate.convertAndSend(destination, message);
    }
}

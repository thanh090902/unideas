package com.ThanhT.Final_project.mq.urgency;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UrgencyEventProducer {

    private final RabbitTemplate rabbitTemplate;

    public void publishUrgentDetected(Long escalationId) {
        rabbitTemplate.convertAndSend(UrgencyMQConfig.EXCHANGE, UrgencyMQConfig.ROUTING_KEY_URGENT_DETECTED,
                UrgentDetectedEvent.builder().escalationId(escalationId).build());
    }
}

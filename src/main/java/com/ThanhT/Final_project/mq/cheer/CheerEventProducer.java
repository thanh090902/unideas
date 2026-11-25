package com.ThanhT.Final_project.mq.cheer;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CheerEventProducer {

    private final RabbitTemplate rabbitTemplate;

    public void publishCheerSent(Long cheerId) {
        rabbitTemplate.convertAndSend(CheerMQConfig.EXCHANGE, CheerMQConfig.ROUTING_KEY_CHEER_SENT,
                CheerSentEvent.builder().cheerId(cheerId).build());
    }
}

package com.ThanhT.Final_project.mq.certificate;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CertificateEventProducer {

    private final RabbitTemplate rabbitTemplate;

    public void publishMintRequested(Long userId, Long courseId) {
        rabbitTemplate.convertAndSend(CertificateMQConfig.EXCHANGE, CertificateMQConfig.ROUTING_KEY_MINT_REQUESTED,
                CertificateMintRequestedEvent.builder().userId(userId).courseId(courseId).build());
    }
}

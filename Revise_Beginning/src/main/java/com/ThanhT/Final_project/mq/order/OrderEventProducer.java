package com.ThanhT.Final_project.mq.order;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class OrderEventProducer {

    private final RabbitTemplate rabbitTemplate;

    public void publishPaymentSucceeded(UUID orderUuid) {
        rabbitTemplate.convertAndSend(OrderMQConfig.EXCHANGE, OrderMQConfig.ROUTING_KEY_PAID,
                OrderEvent.builder().orderUuid(orderUuid).build());
    }

    public void publishPaymentFailed(UUID orderUuid) {
        rabbitTemplate.convertAndSend(OrderMQConfig.EXCHANGE, OrderMQConfig.ROUTING_KEY_FAILED,
                OrderEvent.builder().orderUuid(orderUuid).build());
    }
}

package com.ThanhT.Final_project.mq.order;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class OrderFailedListener {

    // Sending a failure-notification email is a stretch goal (no email template in the current
    // scope yet) - just log it so the event isn't lost, to be completed when the email piece is built later.
    @RabbitListener(queues = OrderMQConfig.QUEUE_NOTIFY)
    public void onOrderFailed(OrderEvent event) {
        log.info("Order payment failed: orderUuid={}", event.getOrderUuid());
    }
}

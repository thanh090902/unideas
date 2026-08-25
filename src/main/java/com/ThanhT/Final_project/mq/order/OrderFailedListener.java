package com.ThanhT.Final_project.mq.order;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class OrderFailedListener {

    // Gui email thong bao that bai la stretch (chua co template email trong scope hien tai) -
    // log lai de khong mat event, hoan thien khi lam phan email o buoc sau.
    @RabbitListener(queues = OrderMQConfig.QUEUE_NOTIFY)
    public void onOrderFailed(OrderEvent event) {
        log.info("Order payment failed: orderUuid={}", event.getOrderUuid());
    }
}

package com.ThanhT.Final_project.mq.order;

import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import com.ThanhT.Final_project.entities.order.OrderEntity;
import com.ThanhT.Final_project.entities.order.OrderItemEntity;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.repositories.order.OrderItemRepository;
import com.ThanhT.Final_project.repositories.order.OrderRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class OrderPaidListener {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final EnrollmentRepository enrollmentRepository;

    @RabbitListener(queues = OrderMQConfig.QUEUE_FULFILLMENT)
    @Transactional
    public void onOrderPaid(OrderEvent event) {

        OrderEntity order = orderRepository.findByUuid(event.getOrderUuid()).orElse(null);
        if (order == null) return; // the event doesn't match any order - skip instead of crashing the consumer

        List<OrderItemEntity> items = orderItemRepository.findByOrderId(order.getId());

        for (OrderItemEntity item : items) {
            // Idempotent: Stripe may retry the webhook, avoid creating a duplicate Enrollment.
            boolean alreadyEnrolled = enrollmentRepository
                    .existsByUserIdAndCourseId(order.getUser().getId(), item.getCourse().getId());
            if (alreadyEnrolled) continue;

            EnrollmentEntity enrollment = new EnrollmentEntity();
            enrollment.setUser(order.getUser());
            enrollment.setCourse(item.getCourse());
            enrollment.setOrderItem(item);
            enrollmentRepository.save(enrollment);
        }
    }
}

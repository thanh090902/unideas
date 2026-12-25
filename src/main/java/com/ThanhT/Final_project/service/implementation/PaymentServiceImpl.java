package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.response.PaymentResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.order.OrderEntity;
import com.ThanhT.Final_project.entities.order.PaymentEntity;
import com.ThanhT.Final_project.enums.OrderStatus;
import com.ThanhT.Final_project.enums.PaymentStatus;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.PaymentMapper;
import com.ThanhT.Final_project.mq.order.OrderEventProducer;
import com.ThanhT.Final_project.repositories.order.OrderRepository;
import com.ThanhT.Final_project.repositories.order.PaymentRepository;
import com.ThanhT.Final_project.service.interfaces.PaymentService;
import com.ThanhT.Final_project.service.interfaces.StripeGateway;
import com.stripe.exception.EventDataObjectDeserializationException;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PaymentServiceImpl implements PaymentService {

    OrderRepository orderRepository;
    PaymentRepository paymentRepository;
    PaymentMapper paymentMapper;
    StripeGateway stripeGateway;
    OrderEventProducer orderEventProducer;
    CurrentUserProvider currentUserProvider;

    private static final String EVENT_CHECKOUT_COMPLETED = "checkout.session.completed";
    private static final String EVENT_CHECKOUT_EXPIRED = "checkout.session.expired";

    // ================= WEBHOOK =================
    @Override
    @Transactional
    public void handleStripeWebhook(String payload, String signatureHeader) {

        Event event = stripeGateway.parseWebhookEvent(payload, signatureHeader);

        switch (event.getType()) {
            case EVENT_CHECKOUT_COMPLETED -> handleCheckoutCompleted(event, payload);
            case EVENT_CHECKOUT_EXPIRED -> handleCheckoutExpired(event, payload);
            default -> { /* Other event types don't need handling yet in the MVP */ }
        }
    }

    private void handleCheckoutCompleted(Event event, String payload) {

        Session session = extractSession(event);
        if (session == null) return;

        OrderEntity order = orderRepository.findByProviderSessionId(session.getId()).orElse(null);
        if (order == null || order.getStatus() == OrderStatus.PAID) return; // idempotent if Stripe retries the webhook

        order.setStatus(OrderStatus.PAID);
        order.setPaidAt(LocalDateTime.now());
        orderRepository.save(order);

        PaymentEntity payment = new PaymentEntity();
        payment.setOrder(order);
        payment.setProviderPaymentIntentId(session.getPaymentIntent());
        payment.setAmount(order.getTotalAmount());
        payment.setCurrency(order.getCurrency());
        payment.setStatus(PaymentStatus.SUCCEEDED);
        payment.setRawWebhookPayload(payload);
        paymentRepository.save(payment);

        orderEventProducer.publishPaymentSucceeded(order.getUuid());
    }

    private void handleCheckoutExpired(Event event, String payload) {

        Session session = extractSession(event);
        if (session == null) return;

        OrderEntity order = orderRepository.findByProviderSessionId(session.getId()).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.PENDING) return;

        order.setStatus(OrderStatus.FAILED);
        orderRepository.save(order);

        PaymentEntity payment = new PaymentEntity();
        payment.setOrder(order);
        payment.setAmount(order.getTotalAmount());
        payment.setCurrency(order.getCurrency());
        payment.setStatus(PaymentStatus.FAILED);
        payment.setRawWebhookPayload(payload);
        paymentRepository.save(payment);

        orderEventProducer.publishPaymentFailed(order.getUuid());
    }

    // getObject() returns empty if the event's apiVersion differs from the SDK version in use (quite likely
    // to happen, since a user's Stripe account may be on a newer API version than stripe-java:29.0.0) - this
    // is known library behavior, NOT a bug in the request. deserializeUnsafe() is Stripe's official fallback
    // mechanism for exactly this case, and it's safe here since we only need id/paymentIntent.
    private Session extractSession(Event event) {
        var deserializer = event.getDataObjectDeserializer();
        Session session = (Session) deserializer.getObject().orElse(null);
        if (session != null) return session;

        try {
            return (Session) deserializer.deserializeUnsafe();
        } catch (EventDataObjectDeserializationException e) {
            return null;
        }
    }

    // ================= PAYMENTS FOR ORDER =================
    @Override
    @Transactional
    public List<PaymentResponse> paymentsForOrder(UUID orderId) {

        OrderEntity order = orderRepository.findByUuid(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));

        UserEntity currentUser = currentUserProvider.getCurrentUser();
        if (!order.getUser().getId().equals(currentUser.getId()) && currentUser.getRole() != UserRole.ADMIN) {
            throw new AppException(ErrorCode.ORDER_NOT_OWNER);
        }

        return paymentRepository.findByOrderId(order.getId()).stream()
                .map(paymentMapper::toResponse)
                .toList();
    }
}

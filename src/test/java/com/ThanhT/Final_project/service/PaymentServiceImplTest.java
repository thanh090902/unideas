package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.order.OrderEntity;
import com.ThanhT.Final_project.enums.OrderStatus;
import com.ThanhT.Final_project.mappers.PaymentMapper;
import com.ThanhT.Final_project.mq.order.OrderEventProducer;
import com.ThanhT.Final_project.repositories.order.OrderRepository;
import com.ThanhT.Final_project.repositories.order.PaymentRepository;
import com.ThanhT.Final_project.service.implementation.PaymentServiceImpl;
import com.ThanhT.Final_project.service.interfaces.StripeGateway;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.checkout.Session;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    OrderRepository orderRepository;
    @Mock
    PaymentRepository paymentRepository;
    @Mock
    PaymentMapper paymentMapper;
    @Mock
    StripeGateway stripeGateway;
    @Mock
    OrderEventProducer orderEventProducer;
    @Mock
    com.ThanhT.Final_project.config.CurrentUserProvider currentUserProvider;

    @InjectMocks
    PaymentServiceImpl paymentService;

    private OrderEntity pendingOrder() {
        OrderEntity order = new OrderEntity();
        order.setId(1L);
        order.setUuid(UUID.randomUUID());
        order.setUser(new UserEntity());
        order.setStatus(OrderStatus.PENDING);
        order.setTotalAmount(new BigDecimal("19.99"));
        order.setCurrency("USD");
        return order;
    }

    private Event mockEventWithSession(String eventType, Session session) {
        Event event = mock(Event.class);
        EventDataObjectDeserializer deserializer = mock(EventDataObjectDeserializer.class);

        when(event.getType()).thenReturn(eventType);
        when(event.getDataObjectDeserializer()).thenReturn(deserializer);
        when(deserializer.getObject()).thenReturn(Optional.of(session));

        return event;
    }

    @Test
    void handleStripeWebhook_marksOrderPaidAndPublishesEvent_whenCheckoutCompleted() {
        OrderEntity order = pendingOrder();

        Session session = mock(Session.class);
        when(session.getId()).thenReturn("sess_123");
        when(session.getPaymentIntent()).thenReturn("pi_123");

        Event event = mockEventWithSession("checkout.session.completed", session);

        when(stripeGateway.parseWebhookEvent("payload", "sig")).thenReturn(event);
        when(orderRepository.findByProviderSessionId("sess_123")).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        paymentService.handleStripeWebhook("payload", "sig");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order.getPaidAt()).isNotNull();
        verify(paymentRepository).save(argThat(p -> "pi_123".equals(p.getProviderPaymentIntentId())));
        verify(orderEventProducer).publishPaymentSucceeded(order.getUuid());
    }

    @Test
    void handleStripeWebhook_fallsBackToDeserializeUnsafe_whenApiVersionMismatchLeavesGetObjectEmpty() throws Exception {
        // getObject() returns empty when the event's apiVersion differs from the SDK version in use - a
        // situation that has ACTUALLY happened (a Stripe account on an API version newer than stripe-java:29.0.0),
        // not a hypothetical - the webhook must still be handled via deserializeUnsafe() instead of silently skipped.
        OrderEntity order = pendingOrder();

        Session session = mock(Session.class);
        when(session.getId()).thenReturn("sess_123");
        when(session.getPaymentIntent()).thenReturn("pi_123");

        Event event = mock(Event.class);
        EventDataObjectDeserializer deserializer = mock(EventDataObjectDeserializer.class);
        when(event.getType()).thenReturn("checkout.session.completed");
        when(event.getDataObjectDeserializer()).thenReturn(deserializer);
        when(deserializer.getObject()).thenReturn(Optional.empty());
        when(deserializer.deserializeUnsafe()).thenReturn(session);

        when(stripeGateway.parseWebhookEvent("payload", "sig")).thenReturn(event);
        when(orderRepository.findByProviderSessionId("sess_123")).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        paymentService.handleStripeWebhook("payload", "sig");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        verify(orderEventProducer).publishPaymentSucceeded(order.getUuid());
    }

    @Test
    void handleStripeWebhook_isIdempotent_whenOrderAlreadyPaid() {
        OrderEntity order = pendingOrder();
        order.setStatus(OrderStatus.PAID);

        Session session = mock(Session.class);
        when(session.getId()).thenReturn("sess_123");

        Event event = mockEventWithSession("checkout.session.completed", session);

        when(stripeGateway.parseWebhookEvent("payload", "sig")).thenReturn(event);
        when(orderRepository.findByProviderSessionId("sess_123")).thenReturn(Optional.of(order));

        paymentService.handleStripeWebhook("payload", "sig");

        verify(orderRepository, never()).save(any());
        verify(paymentRepository, never()).save(any());
        verify(orderEventProducer, never()).publishPaymentSucceeded(any());
    }

    @Test
    void handleStripeWebhook_marksOrderFailed_whenCheckoutExpired() {
        OrderEntity order = pendingOrder();

        Session session = mock(Session.class);
        when(session.getId()).thenReturn("sess_123");

        Event event = mockEventWithSession("checkout.session.expired", session);

        when(stripeGateway.parseWebhookEvent("payload", "sig")).thenReturn(event);
        when(orderRepository.findByProviderSessionId("sess_123")).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        paymentService.handleStripeWebhook("payload", "sig");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.FAILED);
        verify(orderEventProducer).publishPaymentFailed(order.getUuid());
    }

    @Test
    void handleStripeWebhook_ignoresUnhandledEventTypes() {
        Event event = mock(Event.class);
        when(event.getType()).thenReturn("customer.created");

        when(stripeGateway.parseWebhookEvent("payload", "sig")).thenReturn(event);

        paymentService.handleStripeWebhook("payload", "sig");

        verifyNoInteractions(orderRepository, paymentRepository, orderEventProducer);
    }
}

package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.entities.order.OrderEntity;
import com.ThanhT.Final_project.entities.order.OrderItemEntity;
import com.stripe.model.Event;

import java.util.List;

// Boc toan bo static call cua Stripe SDK (Session.create, Webhook.constructEvent) sau interface nay
// de unit test duoc bang Mockito - khong the mock static method cua thu vien ngoai.
public interface StripeGateway {

    StripeCheckoutSession createCheckoutSession(OrderEntity order, List<OrderItemEntity> items);

    Event parseWebhookEvent(String payload, String signatureHeader);
}

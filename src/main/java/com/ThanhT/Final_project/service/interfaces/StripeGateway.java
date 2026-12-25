package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.entities.order.OrderEntity;
import com.ThanhT.Final_project.entities.order.OrderItemEntity;
import com.stripe.model.Event;

import java.util.List;

// Wraps all of the Stripe SDK's static calls (Session.create, Webhook.constructEvent) behind this interface
// so they can be unit tested with Mockito - static methods of a third-party library can't be mocked.
public interface StripeGateway {

    StripeCheckoutSession createCheckoutSession(OrderEntity order, List<OrderItemEntity> items);

    Event parseWebhookEvent(String payload, String signatureHeader);
}

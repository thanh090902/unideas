package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.entities.order.OrderEntity;
import com.ThanhT.Final_project.entities.order.OrderItemEntity;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.service.interfaces.StripeCheckoutSession;
import com.ThanhT.Final_project.service.interfaces.StripeGateway;
import com.stripe.Stripe;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class StripeGatewayImpl implements StripeGateway {

    @Value("${app.stripe.secret-key}")
    private String secretKey;

    @Value("${app.stripe.webhook-secret}")
    private String webhookSecret;

    @Value("${app.stripe.success-url}")
    private String successUrl;

    @Value("${app.stripe.cancel-url}")
    private String cancelUrl;

    @PostConstruct
    void init() {
        Stripe.apiKey = secretKey;
    }

    // ================= CREATE CHECKOUT SESSION =================
    @Override
    public StripeCheckoutSession createCheckoutSession(OrderEntity order, List<OrderItemEntity> items) {

        SessionCreateParams.Builder builder = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl(successUrl + "?orderId=" + order.getUuid())
                .setCancelUrl(cancelUrl + "?orderId=" + order.getUuid())
                .putMetadata("orderUuid", order.getUuid().toString());

        for (OrderItemEntity item : items) {
            builder.addLineItem(SessionCreateParams.LineItem.builder()
                    .setQuantity(1L)
                    .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                            .setCurrency(order.getCurrency().toLowerCase())
                            .setUnitAmount(item.getUnitPrice().multiply(BigDecimal.valueOf(100)).longValueExact())
                            .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                    .setName(item.getCourseTitleSnapshot())
                                    .build())
                            .build())
                    .build());
        }

        try {
            Session session = Session.create(builder.build());
            return new StripeCheckoutSession(session.getId(), session.getUrl());
        } catch (StripeException e) {
            throw new AppException(ErrorCode.PAYMENT_PROVIDER_ERROR);
        }
    }

    // ================= VERIFY WEBHOOK =================
    @Override
    public Event parseWebhookEvent(String payload, String signatureHeader) {
        try {
            return Webhook.constructEvent(payload, signatureHeader, webhookSecret);
        } catch (SignatureVerificationException e) {
            throw new AppException(ErrorCode.INVALID_WEBHOOK_SIGNATURE);
        }
    }
}

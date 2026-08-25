package com.ThanhT.Final_project.service.interfaces;

public record StripeCheckoutSession(
        String sessionId,
        String checkoutUrl
) {
}

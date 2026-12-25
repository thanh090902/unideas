package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.response.PaymentResponse;

import java.util.List;
import java.util.UUID;

public interface PaymentService {

    void handleStripeWebhook(String payload, String signatureHeader);

    List<PaymentResponse> paymentsForOrder(UUID orderId);
}

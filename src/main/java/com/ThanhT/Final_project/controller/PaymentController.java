package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.response.PaymentResponse;
import com.ThanhT.Final_project.service.interfaces.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PaymentController {

    PaymentService paymentService;

    // ================= STRIPE WEBHOOK =================
    // Public - Stripe calls this directly, no JWT. Authenticated via the signature in the Stripe-Signature header.
    @PostMapping("/webhook/stripe")
    public ApiResponse<Void> stripeWebhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String signature,
            HttpServletRequest http
    ) {
        paymentService.handleStripeWebhook(payload, signature);

        return ApiResponse.<Void>builder()
                .message("Webhook processed successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    // ================= PAYMENTS FOR ORDER =================
    @GetMapping("/order/{orderId}")
    public ApiResponse<List<PaymentResponse>> paymentsForOrder(
            @PathVariable UUID orderId,
            HttpServletRequest http
    ) {
        return ApiResponse.<List<PaymentResponse>>builder()
                .result(paymentService.paymentsForOrder(orderId))
                .message("Get payments for order successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }
}

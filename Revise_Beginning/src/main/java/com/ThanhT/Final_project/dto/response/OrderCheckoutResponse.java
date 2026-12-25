package com.ThanhT.Final_project.dto.response;

import java.util.UUID;

public record OrderCheckoutResponse(
        UUID orderId,
        String checkoutUrl
) {
}

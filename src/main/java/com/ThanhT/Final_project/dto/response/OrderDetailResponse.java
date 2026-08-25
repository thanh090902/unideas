package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.OrderStatus;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record OrderDetailResponse(
        UUID orderId,
        OrderStatus status,
        BigDecimal totalAmount,
        String currency,
        List<OrderItemResponse> items,
        LocalDateTime createdAt,
        LocalDateTime paidAt
) {
}

package com.ThanhT.Final_project.dto.response;

import java.math.BigDecimal;

public record OrderItemResponse(
        String courseTitle,
        BigDecimal unitPrice
) {
}

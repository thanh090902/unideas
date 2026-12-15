package com.ThanhT.Final_project.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record CartItemResponse(
        UUID courseId,
        String courseTitle,
        String thumbnailUrl,
        BigDecimal unitPrice
) {
}

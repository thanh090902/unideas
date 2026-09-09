package com.ThanhT.Final_project.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CourseUpdateRequest(

        @NotBlank
        @Size(max = 200)
        String title,

        String description,

        String thumbnailUrl,

        Long categoryId,

        @DecimalMin(value = "0.00")
        BigDecimal price,

        @Size(min = 3, max = 3)
        String currency,

        // null = giu nguyen gia tri hien tai - xem CourseEntity.strictProgressEnabled.
        Boolean strictProgressEnabled
) {
}

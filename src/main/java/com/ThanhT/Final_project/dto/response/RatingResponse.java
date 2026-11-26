package com.ThanhT.Final_project.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record RatingResponse(
        UUID uuid,
        String studentName,
        Integer rating,
        String comment,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}

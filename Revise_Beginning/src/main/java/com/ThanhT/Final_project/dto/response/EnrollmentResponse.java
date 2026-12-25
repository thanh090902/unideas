package com.ThanhT.Final_project.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record EnrollmentResponse(
        UUID courseUuid,
        String courseTitle,
        LocalDateTime enrolledAt,
        Integer progressPercent,
        LocalDateTime completedAt
) {
}

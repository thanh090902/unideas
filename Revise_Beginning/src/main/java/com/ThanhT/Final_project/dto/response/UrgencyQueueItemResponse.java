package com.ThanhT.Final_project.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record UrgencyQueueItemResponse(
        UUID uuid,
        UUID courseUuid,
        String courseTitle,
        UUID postUuid,
        String postContent,
        String authorName,
        LocalDateTime notifiedInstructorAt,
        Integer slaMinutes,
        LocalDateTime acknowledgedAt,
        String acknowledgedByName
) {
}

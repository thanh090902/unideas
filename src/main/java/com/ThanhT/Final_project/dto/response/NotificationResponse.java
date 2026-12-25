package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.NotificationType;

import java.time.LocalDateTime;
import java.util.UUID;

public record NotificationResponse(
        UUID uuid,
        NotificationType type,
        Boolean isUrgent,
        String previewText,
        UUID courseUuid,
        String courseTitle,
        UUID postUuid, // null for a notification not tied to a specific post (e.g. CHEER)
        String triggeredByName,
        LocalDateTime createdAt,
        LocalDateTime readAt
) {
}

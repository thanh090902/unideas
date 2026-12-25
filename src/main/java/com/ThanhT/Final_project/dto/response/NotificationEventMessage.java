package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.NotificationType;

import java.util.UUID;

// Full WS payload (like UrgentAlertMessage) - enough for the bell to show a toast/badge immediately
// without needing to call REST again, see NotificationBell.tsx on the frontend.
public record NotificationEventMessage(
        UUID notificationUuid,
        NotificationType type,
        Boolean isUrgent,
        String previewText,
        UUID courseUuid,
        String courseTitle,
        UUID postUuid
) {
}

package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.NotificationType;

import java.util.UUID;

// Payload WS day du (giong UrgentAlertMessage) - du de bell hien toast/badge ngay ma khong can
// goi lai REST, xem NotificationBell.tsx o frontend.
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

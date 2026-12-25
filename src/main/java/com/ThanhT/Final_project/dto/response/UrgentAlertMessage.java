package com.ThanhT.Final_project.dto.response;

import java.util.UUID;

// Payload pushed over WebSocket to /topic/instructor.{instructorId}.urgent - kept minimal, just enough
// for the instructor to catch the notification and have the UI itself call REST for the full details (see UrgencyController).
public record UrgentAlertMessage(
        UUID escalationUuid,
        UUID courseUuid,
        String courseTitle,
        String postContentPreview
) {
}

package com.ThanhT.Final_project.dto.response;

import java.util.UUID;

// Payload day qua WebSocket toi /topic/instructor.{instructorId}.urgent - giu toi gian, chi du de
// giang vien bat duoc thong bao roi tu vao UI goi lai REST lay chi tiet day du (xem UrgencyController).
public record UrgentAlertMessage(
        UUID escalationUuid,
        UUID courseUuid,
        String courseTitle,
        String postContentPreview
) {
}

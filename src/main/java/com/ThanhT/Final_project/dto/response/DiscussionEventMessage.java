package com.ThanhT.Final_project.dto.response;

import java.util.UUID;

// Tin hieu NHE push qua WebSocket (/topic/course.{uuid}.discussion) - khong mang du lieu bai
// viet/comment day du, chi bao "co gi do thay doi" de client goi lai REST (giu dung 1 noi ap dung
// luat hien thi APPROVED-only, tranh code trung lap 2 duong - xem UrgentNotificationListener,
// cung mo hinh nay da dung cho canh bao khan cap).
public record DiscussionEventMessage(
        String type,
        UUID postUuid,
        UUID commentUuid
) {
    public static final String POST_CREATED = "POST_CREATED";
    public static final String POST_MODERATED = "POST_MODERATED";
    public static final String COMMENT_CREATED = "COMMENT_CREATED";
}

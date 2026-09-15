package com.ThanhT.Final_project.service.interfaces;

public interface AiModerationService {

    record ModerationResult(boolean approved) {}

    record UrgencyResult(boolean urgent, String reason) {}

    // Goi DONG BO trong luc dang tao bai viet (xem CoursePostServiceImpl) - fail-open ve phia
    // "approved"/"not urgent" neu AI service loi/timeout, khong bao gio chan viec dang bai vi
    // 1 dich vu ngoai gap su co.
    ModerationResult moderate(String content);

    UrgencyResult detectUrgency(String content);
}

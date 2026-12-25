package com.ThanhT.Final_project.service.interfaces;

public interface AiModerationService {

    record ModerationResult(boolean approved) {}

    record UrgencyResult(boolean urgent, String reason) {}

    // Called SYNCHRONOUSLY while creating a post (see CoursePostServiceImpl) - fails open toward
    // "approved"/"not urgent" if the AI service errors out/times out, never blocking the post from
    // being published just because an external service had an issue.
    ModerationResult moderate(String content);

    UrgencyResult detectUrgency(String content);
}

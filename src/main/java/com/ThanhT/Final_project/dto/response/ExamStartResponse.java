package com.ThanhT.Final_project.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record ExamStartResponse(
        UUID attemptUuid,
        LocalDateTime expiresAt,
        ExamQuestionViewResponse currentQuestion,
        int questionNumber,
        int totalQuestions
) {
}

package com.ThanhT.Final_project.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ExamStartResponse(
        UUID attemptUuid,
        Instant expiresAt,
        ExamQuestionViewResponse currentQuestion,
        int questionNumber,
        int totalQuestions
) {
}

package com.ThanhT.Final_project.dto.response;

import java.time.LocalDateTime;
import java.util.List;

public record QuizAttemptResultResponse(
        Integer scorePercent,
        LocalDateTime completedAt,
        List<QuizAnswerResultResponse> answers
) {
}

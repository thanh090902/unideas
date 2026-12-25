package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.ExamType;

import java.util.List;
import java.util.UUID;

// For the instructor to reload the Edit form - includes the entire question bank (with correct answers).
public record ExamDetailResponse(
        UUID uuid,
        ExamType type,
        String title,
        Integer timeLimitMinutes,
        Integer passingScorePercent,
        Integer maxAttempts,
        Integer questionsPerAttempt,
        List<ExamQuestionBankItemResponse> questions
) {
}

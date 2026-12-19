package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.ExamType;

import java.util.UUID;

public record ExamResponse(
        UUID uuid,
        ExamType type,
        String title,
        Integer timeLimitMinutes,
        Integer passingScorePercent,
        Integer maxAttempts,
        Integer questionsPerAttempt,
        int questionBankSize
) {
}

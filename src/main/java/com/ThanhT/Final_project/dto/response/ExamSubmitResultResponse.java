package com.ThanhT.Final_project.dto.response;

import java.time.LocalDateTime;

public record ExamSubmitResultResponse(
        Integer scorePercent,
        Boolean passed,
        int correctCount,
        int totalCount,
        LocalDateTime submittedAt
) {
}

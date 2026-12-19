package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.ExamType;

import java.util.List;
import java.util.UUID;

// Danh cho giang vien tai lai form Edit - kem toan bo ngan hang cau hoi (co dap an dung).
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

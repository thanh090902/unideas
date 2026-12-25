package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.ExamAttemptStatus;

import java.time.LocalDateTime;

// Dashboard for the instructor - shows the score + number of suspicious events per attempt, so THEY
// decide rather than the system auto-failing the exam (see ExamProctorEventEntity).
public record ExamAttemptSummaryResponse(
        String studentUsername,
        String studentFullName,
        ExamAttemptStatus status,
        Integer scorePercent,
        Boolean passed,
        Integer tabHiddenCount,
        Integer fullscreenExitCount,
        LocalDateTime submittedAt
) {
}

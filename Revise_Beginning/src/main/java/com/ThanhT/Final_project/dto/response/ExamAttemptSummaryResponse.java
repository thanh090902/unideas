package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.ExamAttemptStatus;

import java.time.LocalDateTime;

// Dashboard cho giang vien - xem diem + so su kien kha nghi tung luot lam, TU QUYET dinh chu khong
// tu dong huy bai (xem ExamProctorEventEntity).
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

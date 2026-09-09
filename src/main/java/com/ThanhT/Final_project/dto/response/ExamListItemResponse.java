package com.ThanhT.Final_project.dto.response;

// Danh sach bai kiem tra kem tien do CUA CHINH hoc vien dang goi - xem ExamService.listForStudent.
public record ExamListItemResponse(
        ExamResponse exam,
        int attemptsUsed,
        int attemptsRemaining,
        Integer bestScorePercent,
        boolean passed
) {
}

package com.ThanhT.Final_project.dto.response;

// List of exams with the progress of the CALLING student themselves - see ExamService.listForStudent.
public record ExamListItemResponse(
        ExamResponse exam,
        int attemptsUsed,
        int attemptsRemaining,
        Integer bestScorePercent,
        boolean passed
) {
}

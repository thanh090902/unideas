package com.ThanhT.Final_project.dto.response;

import java.util.List;

// Only used for the instructor EDITING the exam (GET /exams/{id}) - INCLUDES correctOptionIndex, unlike
// ExamQuestionViewResponse (given to the student taking the exam, which never includes the correct answer).
public record ExamQuestionBankItemResponse(
        String questionText,
        List<String> options,
        Integer correctOptionIndex
) {
}

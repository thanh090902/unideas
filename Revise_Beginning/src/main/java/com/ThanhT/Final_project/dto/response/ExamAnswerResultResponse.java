package com.ThanhT.Final_project.dto.response;

// finished=true nghia la het cau hoi - client goi POST /exams/attempts/{id}/submit tiep theo.
public record ExamAnswerResultResponse(
        boolean finished,
        ExamQuestionViewResponse nextQuestion,
        int questionNumber,
        int totalQuestions
) {
}

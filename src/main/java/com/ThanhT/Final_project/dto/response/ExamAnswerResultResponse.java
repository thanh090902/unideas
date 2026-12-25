package com.ThanhT.Final_project.dto.response;

// finished=true means there are no more questions - the client should next call POST /exams/attempts/{id}/submit.
public record ExamAnswerResultResponse(
        boolean finished,
        ExamQuestionViewResponse nextQuestion,
        int questionNumber,
        int totalQuestions
) {
}

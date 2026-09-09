package com.ThanhT.Final_project.dto.response;

public record QuizAnswerResultResponse(
        Long questionId,
        Integer selectedOptionIndex,
        Integer correctOptionIndex,
        Boolean correct
) {
}

package com.ThanhT.Final_project.dto.response;

import java.util.List;

// Never includes correctOptionIndex - that's only revealed after the quiz is submitted (see QuizAnswerResultResponse).
public record QuizQuestionResponse(
        Long id,
        String questionText,
        List<String> options,
        Integer orderIndex
) {
}

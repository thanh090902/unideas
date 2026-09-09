package com.ThanhT.Final_project.dto.response;

import java.util.List;

public record QuizResponse(
        Long id,
        String title,
        List<QuizQuestionResponse> questions
) {
}

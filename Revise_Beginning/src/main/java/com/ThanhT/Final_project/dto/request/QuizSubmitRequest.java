package com.ThanhT.Final_project.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record QuizSubmitRequest(

        @NotEmpty
        @Valid
        List<QuizSubmitAnswerItem> answers
) {
}

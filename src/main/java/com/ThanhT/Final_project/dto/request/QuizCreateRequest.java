package com.ThanhT.Final_project.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record QuizCreateRequest(

        @NotBlank
        String title,

        @NotEmpty
        @Valid
        List<QuizQuestionRequest> questions
) {
}

package com.ThanhT.Final_project.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record QuizSubmitAnswerItem(

        @NotNull
        Long questionId,

        @NotNull
        @Min(0)
        Integer selectedOptionIndex
) {
}

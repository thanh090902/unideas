package com.ThanhT.Final_project.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

// Index is based on the SHUFFLED option order the client is currently seeing (see ExamQuestionViewResponse),
// not the original index in the question bank.
public record ExamAnswerRequest(

        @NotNull
        @Min(0)
        Integer selectedOptionIndex
) {
}

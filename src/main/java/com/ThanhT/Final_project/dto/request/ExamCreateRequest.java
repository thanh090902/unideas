package com.ThanhT.Final_project.dto.request;

import com.ThanhT.Final_project.enums.ExamType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;

public record ExamCreateRequest(

        @NotNull
        ExamType type,

        @NotBlank
        @Size(max = 200)
        String title,

        @NotNull
        @Positive
        Integer timeLimitMinutes,

        @NotNull
        @Min(1) @Max(100)
        Integer passingScorePercent,

        @NotNull
        @Positive
        Integer maxAttempts,

        @NotNull
        @Positive
        Integer questionsPerAttempt,

        @NotEmpty
        @Valid
        List<ExamQuestionRequest> questions
) {
}

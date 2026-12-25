package com.ThanhT.Final_project.dto.response;

import java.util.List;

// options are already in the SHUFFLED order for this attempt - never includes correctOptionIndex.
public record ExamQuestionViewResponse(
        Long attemptQuestionId,
        String questionText,
        List<String> options
) {
}

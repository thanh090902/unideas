package com.ThanhT.Final_project.dto.response;

import java.util.List;

// options da o dung thu tu XAO TRON cho luot lam nay - khong bao gio kem correctOptionIndex.
public record ExamQuestionViewResponse(
        Long attemptQuestionId,
        String questionText,
        List<String> options
) {
}

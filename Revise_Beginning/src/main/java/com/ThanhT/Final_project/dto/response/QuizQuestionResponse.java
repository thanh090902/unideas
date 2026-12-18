package com.ThanhT.Final_project.dto.response;

import java.util.List;

// Khong bao gio kem correctOptionIndex - chi lo ra sau khi nop bai (xem QuizAnswerResultResponse).
public record QuizQuestionResponse(
        Long id,
        String questionText,
        List<String> options,
        Integer orderIndex
) {
}

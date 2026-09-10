package com.ThanhT.Final_project.dto.response;

import java.util.List;

// Chi dung cho giang vien SUA de (GET /exams/{id}) - KEM correctOptionIndex, khac han
// ExamQuestionViewResponse (dua cho hoc vien lam bai, khong bao gio kem dap an dung).
public record ExamQuestionBankItemResponse(
        String questionText,
        List<String> options,
        Integer correctOptionIndex
) {
}

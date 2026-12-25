package com.ThanhT.Final_project.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

// Index tinh theo thu tu options DA XAO TRON ma client dang thay (xem ExamQuestionViewResponse),
// khong phai index goc trong ngan hang cau hoi.
public record ExamAnswerRequest(

        @NotNull
        @Min(0)
        Integer selectedOptionIndex
) {
}

package com.ThanhT.Final_project.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record VideoCompleteRequest(

        @NotNull
        @Positive
        Integer durationSeconds
) {
}

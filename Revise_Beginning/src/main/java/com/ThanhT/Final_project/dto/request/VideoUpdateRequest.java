package com.ThanhT.Final_project.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VideoUpdateRequest(

        @NotBlank
        @Size(max = 200)
        String title
) {
}

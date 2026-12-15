package com.ThanhT.Final_project.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CartAddItemRequest(

        @NotNull
        UUID courseId
) {
}

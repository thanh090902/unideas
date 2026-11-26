package com.ThanhT.Final_project.dto.request;

import com.ThanhT.Final_project.enums.ReactionType;
import jakarta.validation.constraints.NotNull;

public record ReactionRequest(

        @NotNull
        ReactionType type
) {
}

package com.ThanhT.Final_project.dto.request;

import jakarta.validation.constraints.NotNull;

public record PostModerateRequest(

        @NotNull
        ModerationDecision decision
) {
    public enum ModerationDecision {
        APPROVE,
        REJECT
    }
}

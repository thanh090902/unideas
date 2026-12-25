package com.ThanhT.Final_project.dto.request;

import com.ThanhT.Final_project.enums.ProctorEventType;
import jakarta.validation.constraints.NotNull;

public record ProctorEventRequest(

        @NotNull
        ProctorEventType eventType
) {
}

package com.ThanhT.Final_project.mq.urgency;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UrgentDetectedEvent {
    Long escalationId;
}

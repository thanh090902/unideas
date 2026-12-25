package com.ThanhT.Final_project.mq.cheer;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheerSentEvent {
    Long cheerId;
}

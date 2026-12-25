package com.ThanhT.Final_project.mq.certificate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CertificateMintRequestedEvent {
    Long userId;
    Long courseId;
}

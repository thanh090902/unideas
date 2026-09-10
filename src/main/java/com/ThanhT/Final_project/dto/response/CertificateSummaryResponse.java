package com.ThanhT.Final_project.dto.response;

import com.ThanhT.Final_project.enums.CertificateStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record CertificateSummaryResponse(
        UUID uuid,
        String courseTitle,
        CertificateStatus status,
        Long tokenId,
        String contractAddress,
        Integer chainId,
        String txHash,
        String metadataUri,
        LocalDateTime mintedAt
) {
}

package com.ThanhT.Final_project.dto.response;

import java.time.LocalDateTime;

// Public - viewable without logging in (looked up by wallet address), see CertificateController.
public record CertificateVerifyItemResponse(
        String courseTitle,
        String studentName,
        Long tokenId,
        String contractAddress,
        Integer chainId,
        String txHash,
        String blockExplorerUrl,
        LocalDateTime mintedAt
) {
}

package com.ThanhT.Final_project.dto.response;

import java.time.LocalDateTime;

// Public - khong dang nhap van xem duoc (tra cuu theo dia chi vi), xem CertificateController.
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

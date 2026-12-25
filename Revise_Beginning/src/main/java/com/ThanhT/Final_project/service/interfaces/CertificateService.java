package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.response.CertificateSummaryResponse;
import com.ThanhT.Final_project.dto.response.CertificateVerifyItemResponse;

import java.util.List;
import java.util.UUID;

public interface CertificateService {

    // Goi tu CourseVideoServiceImpl khi enrollment.completedAt vua duoc set.
    void onCourseCompleted(Long userId, Long courseId);

    // Goi tu ExamServiceImpl khi 1 ExamAttempt loai FINAL vua duoc cham dau=true.
    void onFinalExamPassed(Long userId, Long courseId);

    // Goi tu CertificateMintListener (RabbitMQ) - thuc su thuc hien mint on-chain.
    void handleMintRequested(Long userId, Long courseId);

    // Goi tu WalletAuthServiceImpl.verifyLink khi vi vua duoc lien ket thanh cong - kich hoat lai
    // cac certificate dang ket qua PENDING_WALLET cua user nay.
    void retryPendingWalletCertificates(Long userId);

    List<CertificateSummaryResponse> listMine();

    List<CertificateVerifyItemResponse> verifyByWallet(String walletAddress);

    void retryMint(UUID certificateUuid);
}

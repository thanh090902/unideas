package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.response.CertificateSummaryResponse;
import com.ThanhT.Final_project.dto.response.CertificateVerifyItemResponse;

import java.util.List;
import java.util.UUID;

public interface CertificateService {

    // Called from CourseVideoServiceImpl when enrollment.completedAt has just been set.
    void onCourseCompleted(Long userId, Long courseId);

    // Called from ExamServiceImpl when a FINAL-type ExamAttempt has just been graded passed=true.
    void onFinalExamPassed(Long userId, Long courseId);

    // Called from CertificateMintListener (RabbitMQ) - actually performs the on-chain mint.
    void handleMintRequested(Long userId, Long courseId);

    // Called from WalletAuthServiceImpl.verifyLink when a wallet has just been successfully linked - retries
    // this user's certificates that are currently stuck in the PENDING_WALLET state.
    void retryPendingWalletCertificates(Long userId);

    List<CertificateSummaryResponse> listMine();

    List<CertificateVerifyItemResponse> verifyByWallet(String walletAddress);

    void retryMint(UUID certificateUuid);
}

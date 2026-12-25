package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.response.CertificateSummaryResponse;
import com.ThanhT.Final_project.dto.response.CertificateVerifyItemResponse;
import com.ThanhT.Final_project.entities.assessment.CourseExamEntity;
import com.ThanhT.Final_project.entities.assessment.ExamAttemptEntity;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.auth.WalletEntity;
import com.ThanhT.Final_project.entities.certificate.CertificateEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import com.ThanhT.Final_project.enums.CertificateStatus;
import com.ThanhT.Final_project.enums.ExamType;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mq.certificate.CertificateEventProducer;
import com.ThanhT.Final_project.repositories.assessment.CourseExamRepository;
import com.ThanhT.Final_project.repositories.assessment.ExamAttemptRepository;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import com.ThanhT.Final_project.repositories.auth.WalletRepository;
import com.ThanhT.Final_project.repositories.certificate.CertificateRepository;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.service.implementation.CertificateServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.web3j.protocol.Web3j;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CertificateServiceImplTest {

    @Mock
    CertificateRepository certificateRepository;
    @Mock
    EnrollmentRepository enrollmentRepository;
    @Mock
    CourseExamRepository courseExamRepository;
    @Mock
    ExamAttemptRepository examAttemptRepository;
    @Mock
    WalletRepository walletRepository;
    @Mock
    UserRepository userRepository;
    @Mock
    CourseRepository courseRepository;
    @Mock
    CertificateEventProducer certificateEventProducer;
    @Mock
    CurrentUserProvider currentUserProvider;
    @Mock
    Web3j web3j;
    @Mock
    S3Client s3Client;
    @Mock
    S3Presigner s3Presigner;

    CertificateServiceImpl certificateService;

    private void initService() {
        certificateService = new CertificateServiceImpl(
                certificateRepository, enrollmentRepository, courseExamRepository, examAttemptRepository,
                walletRepository, userRepository, courseRepository, certificateEventProducer,
                currentUserProvider, web3j, s3Client, s3Presigner
        );
    }

    private UserEntity user(long id) {
        UserEntity user = new UserEntity();
        user.setId(id);
        user.setFullName("Test Student");
        return user;
    }

    private CourseEntity course(long id) {
        CourseEntity course = new CourseEntity();
        course.setId(id);
        course.setTitle("Test Course");
        return course;
    }

    // ================= ELIGIBILITY: onCourseCompleted / onFinalExamPassed =================

    @Test
    void onCourseCompleted_doesNothing_whenEnrollmentNotCompleted() {
        initService();

        when(enrollmentRepository.findByUserIdAndCourseId(1L, 10L)).thenReturn(Optional.of(new EnrollmentEntity()));

        certificateService.onCourseCompleted(1L, 10L);

        verify(certificateRepository, never()).save(any());
        verify(certificateEventProducer, never()).publishMintRequested(any(), any());
    }

    @Test
    void onCourseCompleted_doesNothing_whenCourseHasFinalExam_butNotPassedYet() {
        initService();

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setCompletedAt(LocalDateTime.now());

        CourseExamEntity finalExam = new CourseExamEntity();
        finalExam.setId(500L);

        when(enrollmentRepository.findByUserIdAndCourseId(1L, 10L)).thenReturn(Optional.of(enrollment));
        when(courseExamRepository.findByCourse_IdAndType(10L, ExamType.FINAL)).thenReturn(Optional.of(finalExam));
        when(examAttemptRepository.findByExam_IdAndUser_Id(500L, 1L)).thenReturn(List.of());

        certificateService.onCourseCompleted(1L, 10L);

        verify(certificateRepository, never()).save(any());
        verify(certificateEventProducer, never()).publishMintRequested(any(), any());
    }

    @Test
    void onCourseCompleted_createsCertificateAndPublishesEvent_whenNoFinalExamConfigured() {
        initService();

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setCompletedAt(LocalDateTime.now());

        when(enrollmentRepository.findByUserIdAndCourseId(1L, 10L)).thenReturn(Optional.of(enrollment));
        when(courseExamRepository.findByCourse_IdAndType(10L, ExamType.FINAL)).thenReturn(Optional.empty());
        when(certificateRepository.findByUserIdAndCourseId(1L, 10L)).thenReturn(Optional.empty());
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L)));
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course(10L)));

        certificateService.onCourseCompleted(1L, 10L);

        verify(certificateRepository).save(argThat(c -> c.getStatus() == CertificateStatus.PENDING_MINT));
        verify(certificateEventProducer).publishMintRequested(1L, 10L);
    }

    @Test
    void onFinalExamPassed_createsCertificate_whenVideoAlreadyCompletedAndExamPassed() {
        initService();

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setCompletedAt(LocalDateTime.now());

        CourseExamEntity finalExam = new CourseExamEntity();
        finalExam.setId(500L);

        ExamAttemptEntity passedAttempt = new ExamAttemptEntity();
        passedAttempt.setPassed(true);

        when(enrollmentRepository.findByUserIdAndCourseId(1L, 10L)).thenReturn(Optional.of(enrollment));
        when(courseExamRepository.findByCourse_IdAndType(10L, ExamType.FINAL)).thenReturn(Optional.of(finalExam));
        when(examAttemptRepository.findByExam_IdAndUser_Id(500L, 1L)).thenReturn(List.of(passedAttempt));
        when(certificateRepository.findByUserIdAndCourseId(1L, 10L)).thenReturn(Optional.empty());
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L)));
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course(10L)));

        certificateService.onFinalExamPassed(1L, 10L);

        verify(certificateEventProducer).publishMintRequested(1L, 10L);
    }

    @Test
    void onCourseCompleted_isIdempotent_whenCertificateAlreadyExists() {
        initService();

        EnrollmentEntity enrollment = new EnrollmentEntity();
        enrollment.setCompletedAt(LocalDateTime.now());

        when(enrollmentRepository.findByUserIdAndCourseId(1L, 10L)).thenReturn(Optional.of(enrollment));
        when(courseExamRepository.findByCourse_IdAndType(10L, ExamType.FINAL)).thenReturn(Optional.empty());
        when(certificateRepository.findByUserIdAndCourseId(1L, 10L)).thenReturn(Optional.of(new CertificateEntity()));

        certificateService.onCourseCompleted(1L, 10L);

        verify(certificateRepository, never()).save(any());
        verify(certificateEventProducer, never()).publishMintRequested(any(), any());
    }

    // ================= HANDLE MINT REQUESTED =================

    @Test
    void handleMintRequested_doesNothing_whenCertificateNotFound() {
        initService();

        when(certificateRepository.findByUserIdAndCourseId(1L, 10L)).thenReturn(Optional.empty());

        certificateService.handleMintRequested(1L, 10L);

        verify(walletRepository, never()).findByUserId(any());
    }

    @Test
    void handleMintRequested_doesNothing_whenAlreadyMinted() {
        initService();

        CertificateEntity certificate = new CertificateEntity();
        certificate.setStatus(CertificateStatus.MINTED);
        when(certificateRepository.findByUserIdAndCourseId(1L, 10L)).thenReturn(Optional.of(certificate));

        certificateService.handleMintRequested(1L, 10L);

        verify(walletRepository, never()).findByUserId(any());
    }

    @Test
    void handleMintRequested_setsPendingWallet_whenNoVerifiedWalletLinked() {
        initService();

        CertificateEntity certificate = new CertificateEntity();
        certificate.setStatus(CertificateStatus.PENDING_MINT);
        when(certificateRepository.findByUserIdAndCourseId(1L, 10L)).thenReturn(Optional.of(certificate));
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.empty());

        certificateService.handleMintRequested(1L, 10L);

        assertThat(certificate.getStatus()).isEqualTo(CertificateStatus.PENDING_WALLET);
        verify(certificateRepository).save(certificate);
    }

    @Test
    void handleMintRequested_marksFailed_whenWalletVerifiedButChainCallErrors() {
        initService();

        CertificateEntity certificate = new CertificateEntity();
        certificate.setUuid(UUID.randomUUID());
        certificate.setUser(user(1L));
        certificate.setCourse(course(10L));
        certificate.setStatus(CertificateStatus.PENDING_MINT);

        WalletEntity wallet = new WalletEntity();
        wallet.setAddress("0x1234567890123456789012345678901234567890");
        wallet.setVerifiedAt(LocalDateTime.now());

        when(certificateRepository.findByUserIdAndCourseId(1L, 10L)).thenReturn(Optional.of(certificate));
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(wallet));

        // web3j/s3Client aren't stubbed at all (default returns null/throws) and the relayer
        // key/contract address isn't configured in this test - it must fail in a controlled way to
        // FAILED, and must not throw an exception out past @RabbitListener (see mintOnChain's try/catch).
        certificateService.handleMintRequested(1L, 10L);

        assertThat(certificate.getStatus()).isEqualTo(CertificateStatus.FAILED);
        verify(certificateRepository, atLeastOnce()).save(certificate);
    }

    // ================= RETRY PENDING WALLET =================

    @Test
    void retryPendingWalletCertificates_republishesOnlyPendingWalletOnes() {
        initService();

        CertificateEntity pendingWallet = new CertificateEntity();
        pendingWallet.setStatus(CertificateStatus.PENDING_WALLET);
        pendingWallet.setCourse(course(10L));

        CertificateEntity alreadyMinted = new CertificateEntity();
        alreadyMinted.setStatus(CertificateStatus.MINTED);
        alreadyMinted.setCourse(course(11L));

        when(certificateRepository.findByUserId(1L)).thenReturn(List.of(pendingWallet, alreadyMinted));

        certificateService.retryPendingWalletCertificates(1L);

        verify(certificateEventProducer).publishMintRequested(1L, 10L);
        verify(certificateEventProducer, never()).publishMintRequested(1L, 11L);
    }

    // ================= RETRY MINT =================

    @Test
    void retryMint_throwsNotFound_whenCertificateDoesNotExist() {
        initService();
        UUID uuid = UUID.randomUUID();
        when(certificateRepository.findByUuid(uuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> certificateService.retryMint(uuid))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.CERTIFICATE_NOT_FOUND));
    }

    @Test
    void retryMint_throwsRetryNotAllowed_whenStatusIsNotFailed() {
        initService();
        UUID uuid = UUID.randomUUID();
        CertificateEntity certificate = new CertificateEntity();
        certificate.setStatus(CertificateStatus.PENDING_MINT);
        when(certificateRepository.findByUuid(uuid)).thenReturn(Optional.of(certificate));

        assertThatThrownBy(() -> certificateService.retryMint(uuid))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.CERTIFICATE_RETRY_NOT_ALLOWED));
    }

    @Test
    void retryMint_republishesEvent_whenStatusIsFailed() {
        initService();
        UUID uuid = UUID.randomUUID();
        CertificateEntity certificate = new CertificateEntity();
        certificate.setStatus(CertificateStatus.FAILED);
        certificate.setUser(user(1L));
        certificate.setCourse(course(10L));
        when(certificateRepository.findByUuid(uuid)).thenReturn(Optional.of(certificate));

        certificateService.retryMint(uuid);

        verify(certificateEventProducer).publishMintRequested(1L, 10L);
    }

    // ================= LIST MINE / VERIFY =================

    @Test
    void listMine_mapsCertificatesForCurrentUser() {
        initService();

        UserEntity currentUser = user(1L);
        CertificateEntity certificate = new CertificateEntity();
        certificate.setUuid(UUID.randomUUID());
        certificate.setUser(currentUser);
        certificate.setCourse(course(10L));
        certificate.setStatus(CertificateStatus.MINTED);
        certificate.setTokenId(3L);

        when(currentUserProvider.getCurrentUser()).thenReturn(currentUser);
        when(certificateRepository.findByUserId(1L)).thenReturn(List.of(certificate));

        List<CertificateSummaryResponse> result = certificateService.listMine();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).courseTitle()).isEqualTo("Test Course");
        assertThat(result.get(0).tokenId()).isEqualTo(3L);
    }

    @Test
    void verifyByWallet_onlyReturnsMintedCertificates_forNormalizedAddress() {
        initService();

        CertificateEntity minted = new CertificateEntity();
        minted.setUser(user(1L));
        minted.setCourse(course(10L));
        minted.setStatus(CertificateStatus.MINTED);
        minted.setTxHash("0xabc");

        CertificateEntity pending = new CertificateEntity();
        pending.setUser(user(2L));
        pending.setCourse(course(11L));
        pending.setStatus(CertificateStatus.PENDING_MINT);

        when(certificateRepository.findByWalletAddress("0xaaa")).thenReturn(List.of(minted, pending));

        List<CertificateVerifyItemResponse> result = certificateService.verifyByWallet("0xAAA");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).txHash()).isEqualTo("0xabc");
        assertThat(result.get(0).blockExplorerUrl()).contains("0xabc");
    }
}

package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.response.CertificateSummaryResponse;
import com.ThanhT.Final_project.dto.response.CertificateVerifyItemResponse;
import com.ThanhT.Final_project.entities.assessment.CourseExamEntity;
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
import com.ThanhT.Final_project.service.interfaces.CertificateService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.web3j.abi.EventEncoder;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Event;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Utf8String;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.methods.request.Transaction;
import org.web3j.protocol.core.methods.response.EthSendTransaction;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tx.RawTransactionManager;
import org.web3j.tx.response.PollingTransactionReceiptProcessor;
import org.web3j.utils.Numeric;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import tools.jackson.databind.ObjectMapper;

import java.math.BigInteger;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CertificateServiceImpl implements CertificateService {

    // Transfer(address indexed from, address indexed to, uint256 indexed tokenId) - all 3 params are
    // indexed, so tokenId is read directly from topics[3], not from the log's "data".
    private static final Event TRANSFER_EVENT = new Event("Transfer", Arrays.asList(
            new TypeReference<Address>(true) {}, new TypeReference<Address>(true) {}, new TypeReference<Uint256>(true) {}
    ));

    CertificateRepository certificateRepository;
    EnrollmentRepository enrollmentRepository;
    CourseExamRepository courseExamRepository;
    ExamAttemptRepository examAttemptRepository;
    WalletRepository walletRepository;
    UserRepository userRepository;
    CourseRepository courseRepository;
    CertificateEventProducer certificateEventProducer;
    CurrentUserProvider currentUserProvider;
    Web3j web3j;
    S3Client s3Client;
    S3Presigner s3Presigner;

    ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.aws.s3.bucket}")
    @NonFinal
    String bucket;

    @Value("${app.web3.chain-id}")
    @NonFinal
    long chainId;

    @Value("${app.web3.relayer-private-key}")
    @NonFinal
    String relayerPrivateKey;

    @Value("${app.web3.contract-address}")
    @NonFinal
    String contractAddress;

    @Value("${app.web3.metadata-presign-get-ttl-minutes}")
    @NonFinal
    long metadataPresignTtlMinutes;

    // ================= TRIGGER: COURSE COMPLETED =================
    @Override
    @Transactional
    public void onCourseCompleted(Long userId, Long courseId) {
        tryRequestMint(userId, courseId);
    }

    // ================= TRIGGER: FINAL EXAM PASSED =================
    @Override
    @Transactional
    public void onFinalExamPassed(Long userId, Long courseId) {
        tryRequestMint(userId, courseId);
    }

    // Certificate issuance condition (Module 08): must have finished watching all videos (enrollment.completedAt != null) AND,
    // IF the course has a FINAL exam, must have at least one attempt with pass=true. A course with no FINAL
    // exam has no additional constraint - keep the original design (just finishing the videos is enough).
    private void tryRequestMint(Long userId, Long courseId) {

        EnrollmentEntity enrollment = enrollmentRepository.findByUserIdAndCourseId(userId, courseId).orElse(null);
        if (enrollment == null || enrollment.getCompletedAt() == null) return;

        var finalExam = courseExamRepository.findByCourse_IdAndType(courseId, ExamType.FINAL);
        if (finalExam.isPresent()) {
            boolean passedFinal = examAttemptRepository.findByExam_IdAndUser_Id(finalExam.get().getId(), userId).stream()
                    .anyMatch(a -> Boolean.TRUE.equals(a.getPassed()));
            if (!passedFinal) return;
        }

        // Idempotent: if a certificate record already exists for this (user, course) pair, don't create it again.
        if (certificateRepository.findByUserIdAndCourseId(userId, courseId).isPresent()) return;

        UserEntity user = userRepository.findById(userId).orElse(null);
        CourseEntity course = courseRepository.findById(courseId).orElse(null);
        if (user == null || course == null) return;

        CertificateEntity certificate = new CertificateEntity();
        certificate.setUser(user);
        certificate.setCourse(course);
        certificate.setStatus(CertificateStatus.PENDING_MINT);
        certificateRepository.save(certificate);

        certificateEventProducer.publishMintRequested(userId, courseId);
    }

    // ================= HANDLE MINT REQUEST (called from CertificateMintListener) =================
    @Override
    @Transactional
    public void handleMintRequested(Long userId, Long courseId) {

        CertificateEntity certificate = certificateRepository.findByUserIdAndCourseId(userId, courseId).orElse(null);
        if (certificate == null || certificate.getStatus() == CertificateStatus.MINTED) return;

        WalletEntity wallet = walletRepository.findByUserId(userId)
                .filter(w -> w.getVerifiedAt() != null)
                .orElse(null);

        if (wallet == null) {
            certificate.setStatus(CertificateStatus.PENDING_WALLET);
            certificateRepository.save(certificate);
            return; // WalletAuthServiceImpl.verifyLink will trigger this again once the wallet gets linked later
        }

        mintOnChain(certificate, wallet.getAddress());
    }

    // ================= RETRY PENDING WALLET (called from WalletAuthServiceImpl when a wallet just got linked) =================
    @Override
    @Transactional
    public void retryPendingWalletCertificates(Long userId) {
        certificateRepository.findByUserId(userId).stream()
                .filter(c -> c.getStatus() == CertificateStatus.PENDING_WALLET)
                .forEach(c -> certificateEventProducer.publishMintRequested(userId, c.getCourse().getId()));
    }

    // ================= RETRY MINT (admin) =================
    @Override
    @Transactional
    public void retryMint(UUID certificateUuid) {

        CertificateEntity certificate = certificateRepository.findByUuid(certificateUuid)
                .orElseThrow(() -> new AppException(ErrorCode.CERTIFICATE_NOT_FOUND));

        if (certificate.getStatus() != CertificateStatus.FAILED) {
            throw new AppException(ErrorCode.CERTIFICATE_RETRY_NOT_ALLOWED);
        }

        certificateEventProducer.publishMintRequested(certificate.getUser().getId(), certificate.getCourse().getId());
    }

    // ================= LIST MINE =================
    @Override
    @Transactional
    public List<CertificateSummaryResponse> listMine() {
        UserEntity currentUser = currentUserProvider.getCurrentUser();
        return certificateRepository.findByUserId(currentUser.getId()).stream()
                .map(c -> new CertificateSummaryResponse(
                        c.getUuid(), c.getCourse().getTitle(), c.getStatus(), c.getTokenId(),
                        c.getContractAddress(), c.getChainId(), c.getTxHash(), c.getMetadataUri(), c.getMintedAt()
                ))
                .toList();
    }

    // ================= VERIFY BY WALLET (public) =================
    @Override
    @Transactional
    public List<CertificateVerifyItemResponse> verifyByWallet(String walletAddress) {
        String normalized = walletAddress.toLowerCase();
        return certificateRepository.findByWalletAddress(normalized).stream()
                .filter(c -> c.getStatus() == CertificateStatus.MINTED)
                .map(c -> new CertificateVerifyItemResponse(
                        c.getCourse().getTitle(),
                        c.getUser().getFullName(),
                        c.getTokenId(),
                        c.getContractAddress(),
                        c.getChainId(),
                        c.getTxHash(),
                        "https://amoy.polygonscan.com/tx/" + c.getTxHash(),
                        c.getMintedAt()
                ))
                .toList();
    }

    // ================= MINT ON CHAIN =================
    // Catch all errors into FAILED instead of throwing - this is a @RabbitListener, and throwing an exception
    // would cause the message to be requeued continuously (there's no separate dead-letter/retry policy here), leading to a wasteful CPU loop.
    private void mintOnChain(CertificateEntity certificate, String walletAddress) {
        try {
            if (relayerPrivateKey == null || relayerPrivateKey.isBlank()
                    || contractAddress == null || contractAddress.isBlank()) {
                throw new IllegalStateException(
                        "WEB3_RELAYER_PRIVATE_KEY / WEB3_CONTRACT_ADDRESS chua duoc cau hinh o backend");
            }

            UserEntity user = certificate.getUser();
            CourseEntity course = certificate.getCourse();

            String metadataJson = buildMetadataJson(user, course);
            String metadataKey = "certificates/%s.json".formatted(certificate.getUuid());
            s3Client.putObject(
                    PutObjectRequest.builder().bucket(bucket).key(metadataKey).contentType("application/json").build(),
                    RequestBody.fromString(metadataJson)
            );
            String metadataUri = presignMetadataGet(metadataKey);

            Function mintFunction = new Function(
                    "mint",
                    Arrays.asList(new Address(walletAddress), new Utf8String(metadataUri)),
                    Collections.singletonList(new TypeReference<Uint256>() {})
            );
            String encodedFunction = FunctionEncoder.encode(mintFunction);

            Credentials relayer = Credentials.create(relayerPrivateKey);
            RawTransactionManager txManager = new RawTransactionManager(web3j, relayer, chainId);

            // Don't use a fixed gas price/limit (DefaultGasProvider.GAS_LIMIT ~4.3 million is a worst-case
            // safety ceiling, way too high for a simple mint call - actually measured at only
            // ~136k gas). Query the network directly to match the current moment, avoiding both underpaying
            // (every network has its own minimum, and it changes often) and overpaying by too much (draining the relayer wallet).
            BigInteger networkGasPrice = web3j.ethGasPrice().send().getGasPrice();
            BigInteger gasPrice = networkGasPrice.multiply(BigInteger.TWO);

            Transaction estimateTx = Transaction.createFunctionCallTransaction(
                    relayer.getAddress(), null, null, null, contractAddress, BigInteger.ZERO, encodedFunction
            );
            BigInteger estimatedGas = web3j.ethEstimateGas(estimateTx).send().getAmountUsed();
            BigInteger gasLimit = estimatedGas.multiply(BigInteger.valueOf(3)).divide(BigInteger.TWO); // +50% buffer

            EthSendTransaction sendResponse = txManager.sendTransaction(
                    gasPrice, gasLimit,
                    contractAddress, encodedFunction, BigInteger.ZERO, false
            );
            if (sendResponse.hasError()) {
                throw new IllegalStateException("Mint tx bi tu choi: " + sendResponse.getError().getMessage());
            }

            String txHash = sendResponse.getTransactionHash();
            TransactionReceipt receipt = new PollingTransactionReceiptProcessor(web3j, 3000, 40)
                    .waitForTransactionReceipt(txHash);
            if (!receipt.isStatusOK()) {
                throw new IllegalStateException("Giao dich mint bi revert on-chain");
            }

            BigInteger tokenId = extractTokenId(receipt);

            certificate.setWalletAddress(walletAddress);
            certificate.setTokenId(tokenId.longValue());
            certificate.setContractAddress(contractAddress);
            certificate.setChainId((int) chainId);
            certificate.setTxHash(txHash);
            certificate.setMetadataUri(metadataUri);
            certificate.setStatus(CertificateStatus.MINTED);
            certificate.setMintedAt(LocalDateTime.now());
            certificateRepository.save(certificate);

        } catch (Exception e) {
            log.error("Mint chung chi that bai (certificate={}): {}", certificate.getUuid(), e.getMessage(), e);
            certificate.setStatus(CertificateStatus.FAILED);
            certificateRepository.save(certificate);
        }
    }

    private BigInteger extractTokenId(TransactionReceipt receipt) {
        String transferSignature = EventEncoder.encode(TRANSFER_EVENT);
        return receipt.getLogs().stream()
                .filter(l -> !l.getTopics().isEmpty() && l.getTopics().get(0).equals(transferSignature))
                .findFirst()
                .map(l -> Numeric.toBigInt(l.getTopics().get(3)))
                .orElseThrow(() -> new IllegalStateException("Khong tim thay Transfer event trong receipt mint"));
    }

    private String buildMetadataJson(UserEntity user, CourseEntity course) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("name", course.getTitle() + " Certificate");
        metadata.put("description", "Issued to %s for completing %s".formatted(user.getFullName(), course.getTitle()));
        metadata.put("attributes", List.of(
                Map.of("trait_type", "Course", "value", course.getTitle()),
                Map.of("trait_type", "Student", "value", user.getFullName()),
                Map.of("trait_type", "Completion Date", "value", LocalDateTime.now().toString())
        ));
        return objectMapper.writeValueAsString(metadata);
    }

    private String presignMetadataGet(String key) {
        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(metadataPresignTtlMinutes))
                .getObjectRequest(GetObjectRequest.builder().bucket(bucket).key(key).build())
                .build();
        return s3Presigner.presignGetObject(presignRequest).url().toString();
    }
}

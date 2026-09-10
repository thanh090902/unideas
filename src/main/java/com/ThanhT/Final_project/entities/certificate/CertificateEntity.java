package com.ThanhT.Final_project.entities.certificate;

import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.enums.CertificateStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "certificates",
        indexes = {
                @Index(name = "idx_certificates_uuid", columnList = "uuid"),
                @Index(name = "idx_certificates_user_course", columnList = "user_id, course_id")
        }
)
@Getter
@Setter
public class CertificateEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID uuid;

    @PrePersist
    protected void prePersist() {
        if (uuid == null) uuid = UUID.randomUUID();
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", nullable = false)
    private CourseEntity course;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CertificateStatus status = CertificateStatus.PENDING_WALLET;

    @Column(name = "wallet_address", length = 42)
    private String walletAddress;

    @Column(name = "token_id")
    private Long tokenId;

    @Column(name = "contract_address", length = 42)
    private String contractAddress;

    @Column(name = "chain_id")
    private Integer chainId;

    @Column(name = "tx_hash", length = 66)
    private String txHash;

    // URL S3 presigned GET (TTL dai, xem CertificateServiceImpl) toi file JSON metadata - day chinh
    // la gia tri tokenURI tren chain. Han che biet truoc: presigned URL se het han sau vai ngay,
    // khong phai giai phap luu tru vinh vien that su (production that can IPFS/pinning service) -
    // du voi do an nay la du de demo/cham diem.
    @Column(name = "metadata_uri", length = 500)
    private String metadataUri;

    @Column(name = "minted_at")
    private LocalDateTime mintedAt;
}

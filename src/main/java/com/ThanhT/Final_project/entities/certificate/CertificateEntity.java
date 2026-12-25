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

    // A presigned S3 GET URL (long TTL, see CertificateServiceImpl) to the JSON metadata file - this is
    // exactly the tokenURI value on-chain. Known limitation: the presigned URL will expire after a few
    // days, so it isn't a truly permanent storage solution (a real production setup would need
    // IPFS/a pinning service) - but it's good enough to demo/grade this project.
    @Column(name = "metadata_uri", length = 500)
    private String metadataUri;

    @Column(name = "minted_at")
    private LocalDateTime mintedAt;
}

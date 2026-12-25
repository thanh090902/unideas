package com.ThanhT.Final_project.entities.auth;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

// At most 1 wallet per user in the MVP. Registration/login is always password-first - linking a wallet
// is a secondary step, done after already being logged in (see WalletAuthServiceImpl.requestLinkNonce).
@Entity
@Table(
        name = "wallets",
        indexes = {
                @Index(name = "idx_wallets_address", columnList = "address")
        }
)
@Getter
@Setter
public class WalletEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserEntity user;

    // Always stored lowercase - wallet address comparison is case-insensitive (see WalletAuthServiceImpl.normalize).
    @Column(nullable = false, unique = true, length = 42)
    private String address;

    // The current challenge - null after a successful verify (see WalletAuthServiceImpl).
    @Column(length = 64)
    private String nonce;

    @Column(name = "nonce_expires_at")
    private LocalDateTime nonceExpiresAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;
}

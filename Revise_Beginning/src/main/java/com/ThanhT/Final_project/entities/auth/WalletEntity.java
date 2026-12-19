package com.ThanhT.Final_project.entities.auth;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

// 1 user toi da 1 vi trong MVP. Dang ky/dang nhap luon bang password truoc - lien ket vi la buoc
// phu, thuc hien sau khi da dang nhap (xem WalletAuthServiceImpl.requestLinkNonce).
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

    // Luon luu chu thuong - so sanh dia chi vi khong phan biet hoa/thuong (xem WalletAuthServiceImpl.normalize).
    @Column(nullable = false, unique = true, length = 42)
    private String address;

    // Challenge hien tai - null sau khi verify thanh cong (xem WalletAuthServiceImpl).
    @Column(length = 64)
    private String nonce;

    @Column(name = "nonce_expires_at")
    private LocalDateTime nonceExpiresAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;
}

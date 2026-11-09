package com.example.revise.entities.auth;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

// Refresh token KHONG phai JWT - chi la 1 chuoi ngau nhien luu trong DB kem revoked + expiryDate.
// LocalDateTime o day AN TOAN (khac voi bug Instant/LocalDateTime cua bai thi o project goc) vi
// expiryDate chi duoc backend tu so sanh voi LocalDateTime.now() CUNG TREN SERVER - khong bao gio
// bi gui ve client de client tu parse/so sanh nhu truong hop ExamAttemptEntity.expiresAt.
@Entity
@Table(
        name = "refresh_tokens",
        indexes = { @Index(name = "idx_refresh_tokens_token", columnList = "token") }
)
@Getter
@Setter
public class RefreshTokenEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String token;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "expiry_date", nullable = false)
    private LocalDateTime expiryDate;

    @Column(nullable = false)
    private boolean revoked = false;
}

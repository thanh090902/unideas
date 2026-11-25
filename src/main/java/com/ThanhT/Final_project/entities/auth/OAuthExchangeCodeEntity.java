package com.ThanhT.Final_project.entities.auth;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

// Ma trao doi 1 lan, song ngan - cau noi giua redirect OAuth2 (dieu huong trinh duyet, khong the tra
// JSON) va buoc doi lay JWT that qua POST /auth/oauth2/exchange (xem OAuth2ServiceImpl). KHONG
// bao gio dat accessToken/refreshToken truc tiep tren URL.
@Entity
@Table(name = "oauth_exchange_codes")
@Getter
@Setter
public class OAuthExchangeCodeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private UUID code;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "used_at")
    private LocalDateTime usedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void prePersist() {
        if (code == null) code = UUID.randomUUID();
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}

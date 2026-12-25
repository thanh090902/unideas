package com.ThanhT.Final_project.entities.auth;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

// A short-lived, one-time exchange code - the bridge between the OAuth2 redirect (a browser redirect
// can't return JSON) and the subsequent step of fetching the real JWT via POST /auth/oauth2/exchange
// (see OAuth2ServiceImpl). NEVER put accessToken/refreshToken directly on the URL.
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

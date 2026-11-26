package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.dto.response.AuthResponse;
import com.ThanhT.Final_project.config.JwtService;
import com.ThanhT.Final_project.entities.auth.OAuthAccountEntity;
import com.ThanhT.Final_project.entities.auth.OAuthExchangeCodeEntity;
import com.ThanhT.Final_project.entities.auth.RefreshTokenEntity;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.enums.OAuthProvider;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.repositories.auth.OAuthAccountRepository;
import com.ThanhT.Final_project.repositories.auth.OAuthExchangeCodeRepository;
import com.ThanhT.Final_project.repositories.auth.RefreshTokenRepository;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import com.ThanhT.Final_project.service.interfaces.OAuth2Service;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OAuth2ServiceImpl implements OAuth2Service {

    UserRepository userRepository;
    OAuthAccountRepository oAuthAccountRepository;
    OAuthExchangeCodeRepository oAuthExchangeCodeRepository;
    RefreshTokenRepository refreshTokenRepository;
    PasswordEncoder passwordEncoder;
    JwtService jwtService;

    // Client dung chung cho ca GitHub va Google - khong gan baseUrl co dinh vi 2 provider dung
    // host khac nhau cho token vs userinfo (giong tinh than RestClient rieng trong AiModerationServiceImpl).
    RestClient restClient = RestClient.create();

    @Value("${app.oauth2.github.client-id}")
    @NonFinal
    String githubClientId;

    @Value("${app.oauth2.github.client-secret}")
    @NonFinal
    String githubClientSecret;

    @Value("${app.oauth2.google.client-id}")
    @NonFinal
    String googleClientId;

    @Value("${app.oauth2.google.client-secret}")
    @NonFinal
    String googleClientSecret;

    @Value("${app.oauth2.backend-base-url}")
    @NonFinal
    String backendBaseUrl;

    private static final long REFRESH_TOKEN_TTL_DAYS = 7;
    private static final long EXCHANGE_CODE_TTL_MINUTES = 2;

    private record OAuthUserInfo(String providerUserId, String email, String fullName, String avatarUrl) {}

    // ================= BUILD AUTHORIZE URL =================
    @Override
    public String buildAuthorizeUrl(OAuthProvider provider, String state) {
        String redirectUri = callbackUrl(provider);
        return switch (provider) {
            case GITHUB -> "https://github.com/login/oauth/authorize?client_id=%s&redirect_uri=%s&scope=%s&state=%s"
                    .formatted(encode(githubClientId), encode(redirectUri), encode("read:user user:email"), encode(state));
            case GOOGLE -> "https://accounts.google.com/o/oauth2/v2/auth?client_id=%s&redirect_uri=%s&response_type=code&scope=%s&state=%s"
                    .formatted(encode(googleClientId), encode(redirectUri), encode("openid email profile"), encode(state));
        };
    }

    // ================= COMPLETE LOGIN (goi sau khi provider redirect ve callback) =================
    @Override
    @Transactional
    public String completeLogin(OAuthProvider provider, String code) {
        OAuthUserInfo info = switch (provider) {
            case GITHUB -> fetchGithubProfile(code);
            case GOOGLE -> fetchGoogleProfile(code);
        };

        UserEntity user = findOrCreateUser(provider, info);

        OAuthExchangeCodeEntity exchange = new OAuthExchangeCodeEntity();
        exchange.setUser(user);
        exchange.setExpiresAt(LocalDateTime.now().plusMinutes(EXCHANGE_CODE_TTL_MINUTES));
        oAuthExchangeCodeRepository.save(exchange);

        return exchange.getCode().toString();
    }

    // ================= EXCHANGE (doi ma 1 lan lay JWT that) =================
    @Override
    @Transactional
    public AuthResponse exchange(String code) {
        UUID parsed;
        try {
            parsed = UUID.fromString(code);
        } catch (IllegalArgumentException e) {
            throw new AppException(ErrorCode.OAUTH2_EXCHANGE_CODE_INVALID);
        }

        OAuthExchangeCodeEntity exchange = oAuthExchangeCodeRepository.findByCode(parsed)
                .orElseThrow(() -> new AppException(ErrorCode.OAUTH2_EXCHANGE_CODE_INVALID));

        if (exchange.getUsedAt() != null || exchange.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new AppException(ErrorCode.OAUTH2_EXCHANGE_CODE_INVALID);
        }

        exchange.setUsedAt(LocalDateTime.now());
        oAuthExchangeCodeRepository.save(exchange);

        UserEntity user = exchange.getUser();
        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        String accessToken = jwtService.generateAccessToken(user);
        RefreshTokenEntity refreshToken = createRefreshToken(user);

        return new AuthResponse(accessToken, refreshToken.getToken());
    }

    // ================= FIND OR CREATE USER =================

    private UserEntity findOrCreateUser(OAuthProvider provider, OAuthUserInfo info) {
        Optional<OAuthAccountEntity> existingLink =
                oAuthAccountRepository.findByProviderAndProviderUserId(provider, info.providerUserId());
        if (existingLink.isPresent()) {
            return existingLink.get().getUser();
        }

        // Email da duoc provider xac thuc - tin tuong de tu dong lien ket vao tai khoan password
        // da ton tai cung email, thay vi tao tai khoan trung lap.
        UserEntity user = userRepository.findByEmail(info.email()).orElseGet(() -> createNewUser(info));

        OAuthAccountEntity link = new OAuthAccountEntity();
        link.setUser(user);
        link.setProvider(provider);
        link.setProviderUserId(info.providerUserId());
        oAuthAccountRepository.save(link);

        return user;
    }

    private UserEntity createNewUser(OAuthUserInfo info) {
        UserEntity user = new UserEntity();
        user.setEmail(info.email());
        user.setUsername(generateUniqueUsername(info.email()));
        user.setFullName(info.fullName() != null && !info.fullName().isBlank() ? info.fullName() : info.email());
        // Mat khau ngau nhien khong bao gio dung toi - tai khoan OAuth2 chi dang nhap qua provider,
        // khong doi schema users.password_hash (van NOT NULL) de tranh anh huong cac luong khac.
        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setRole(UserRole.STUDENT);
        // Provider da xac thuc email roi - khong can qua buoc kich hoat email nhu dang ky password.
        user.setActive(true);
        if (info.avatarUrl() != null && !info.avatarUrl().isBlank()) {
            user.setAvatarUrl(info.avatarUrl());
        }
        return userRepository.save(user);
    }

    private String generateUniqueUsername(String email) {
        String base = email.substring(0, email.indexOf('@')).replaceAll("[^a-zA-Z0-9]", "").toLowerCase();
        if (base.length() < 4) base = (base + "user").substring(0, Math.max(4, base.length()));
        String candidate = base;
        int suffix = 0;
        while (userRepository.existsByUsername(candidate)) {
            suffix++;
            candidate = base + suffix;
        }
        return candidate;
    }

    // ================= GITHUB =================

    private record GithubTokenResponse(@JsonProperty("access_token") String accessToken) {}
    private record GithubUserResponse(Long id, String name, String email, @JsonProperty("avatar_url") String avatarUrl) {}
    private record GithubEmailResponse(String email, boolean primary, boolean verified) {}

    private OAuthUserInfo fetchGithubProfile(String code) {
        try {
            GithubTokenResponse tokenResponse = restClient.post()
                    .uri("https://github.com/login/oauth/access_token")
                    .header("Accept", "application/json")
                    .body(Map.of(
                            "client_id", githubClientId,
                            "client_secret", githubClientSecret,
                            "code", code,
                            "redirect_uri", callbackUrl(OAuthProvider.GITHUB)
                    ))
                    .retrieve()
                    .body(GithubTokenResponse.class);

            if (tokenResponse == null || tokenResponse.accessToken() == null) {
                throw new AppException(ErrorCode.OAUTH2_PROVIDER_ERROR);
            }

            GithubUserResponse profile = restClient.get()
                    .uri("https://api.github.com/user")
                    .header("Authorization", "Bearer " + tokenResponse.accessToken())
                    .retrieve()
                    .body(GithubUserResponse.class);

            if (profile == null) throw new AppException(ErrorCode.OAUTH2_PROVIDER_ERROR);

            String email = profile.email();
            if (email == null) {
                // GitHub co the an email chinh tren /user - lay tu /user/emails, chon email
                // primary + verified (xem GithubEmailResponse).
                GithubEmailResponse[] emails = restClient.get()
                        .uri("https://api.github.com/user/emails")
                        .header("Authorization", "Bearer " + tokenResponse.accessToken())
                        .retrieve()
                        .body(GithubEmailResponse[].class);
                email = Arrays.stream(emails != null ? emails : new GithubEmailResponse[0])
                        .filter(e -> e.primary() && e.verified())
                        .map(GithubEmailResponse::email)
                        .findFirst()
                        .orElseThrow(() -> new AppException(ErrorCode.OAUTH2_PROVIDER_ERROR));
            }

            return new OAuthUserInfo(String.valueOf(profile.id()), email, profile.name(), profile.avatarUrl());
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            log.error("GitHub OAuth2 exchange failed: {}", e.getMessage());
            throw new AppException(ErrorCode.OAUTH2_PROVIDER_ERROR);
        }
    }

    // ================= GOOGLE =================

    private record GoogleTokenResponse(@JsonProperty("access_token") String accessToken) {}
    private record GoogleUserInfoResponse(String sub, String email, String name, String picture) {}

    private OAuthUserInfo fetchGoogleProfile(String code) {
        try {
            String form = "client_id=%s&client_secret=%s&code=%s&redirect_uri=%s&grant_type=authorization_code"
                    .formatted(encode(googleClientId), encode(googleClientSecret), encode(code), encode(callbackUrl(OAuthProvider.GOOGLE)));

            GoogleTokenResponse tokenResponse = restClient.post()
                    .uri("https://oauth2.googleapis.com/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(GoogleTokenResponse.class);

            if (tokenResponse == null || tokenResponse.accessToken() == null) {
                throw new AppException(ErrorCode.OAUTH2_PROVIDER_ERROR);
            }

            GoogleUserInfoResponse profile = restClient.get()
                    .uri("https://openidconnect.googleapis.com/v1/userinfo")
                    .header("Authorization", "Bearer " + tokenResponse.accessToken())
                    .retrieve()
                    .body(GoogleUserInfoResponse.class);

            if (profile == null || profile.email() == null) throw new AppException(ErrorCode.OAUTH2_PROVIDER_ERROR);

            return new OAuthUserInfo(profile.sub(), profile.email(), profile.name(), profile.picture());
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            log.error("Google OAuth2 exchange failed: {}", e.getMessage());
            throw new AppException(ErrorCode.OAUTH2_PROVIDER_ERROR);
        }
    }

    // ================= HELPER =================

    private String callbackUrl(OAuthProvider provider) {
        return "%s/auth/oauth2/%s/callback".formatted(backendBaseUrl, provider.name().toLowerCase());
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private RefreshTokenEntity createRefreshToken(UserEntity user) {
        RefreshTokenEntity token = new RefreshTokenEntity();
        token.setUser(user);
        token.setToken(UUID.randomUUID().toString());
        token.setExpiryDate(LocalDateTime.now().plusDays(REFRESH_TOKEN_TTL_DAYS));
        token.setRevoked(false);
        return refreshTokenRepository.save(token);
    }
}

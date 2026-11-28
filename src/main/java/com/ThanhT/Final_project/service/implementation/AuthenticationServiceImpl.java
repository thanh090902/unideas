package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CustomUserPrincipal;
import com.ThanhT.Final_project.config.JwtService;
import com.ThanhT.Final_project.dto.request.LoginRequest;
import com.ThanhT.Final_project.dto.request.RegisterRequest;
import com.ThanhT.Final_project.dto.response.AuthResponse;
import com.ThanhT.Final_project.dto.response.UserResponse;
import com.ThanhT.Final_project.entities.auth.EmailVerificationTokenEntity;
import com.ThanhT.Final_project.entities.auth.RefreshTokenEntity;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mail.EmailTemplateBuilder;
import com.ThanhT.Final_project.mappers.UserMapper;
import com.ThanhT.Final_project.repositories.auth.EmailVerificationTokenRepository;
import com.ThanhT.Final_project.repositories.auth.RefreshTokenRepository;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import com.ThanhT.Final_project.service.interfaces.AuthenticationService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthenticationServiceImpl implements AuthenticationService {

    PasswordEncoder passwordEncoder;
    UserRepository userRepository;
    RefreshTokenRepository refreshTokenRepository;
    EmailVerificationTokenRepository emailVerificationTokenRepository;
    UserMapper userMapper;
    JwtService jwtService;
    JavaMailSender mailSender;
    EmailTemplateBuilder emailTemplateBuilder;

    @Value("${app.urgency.mail-from}")
    @NonFinal
    String mailFrom;

    @Value("${app.frontend-base-url}")
    @NonFinal
    String frontendBaseUrl;

    // Khop voi "refresh 7 ngay rotate" da chot trong tai lieu dac ta - khong can tunable qua env.
    private static final long REFRESH_TOKEN_TTL_DAYS = 7;
    private static final long EMAIL_VERIFICATION_TTL_HOURS = 24;

    // ================= REGISTER =================
    @Override
    @Transactional
    public UserResponse register(RegisterRequest request) {

        if (userRepository.existsByEmail(request.email())) {
            throw new AppException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        if (userRepository.existsByUsername(request.username())) {
            throw new AppException(ErrorCode.USERNAME_ALREADY_EXISTS);
        }

        UserEntity user = new UserEntity();
        user.setEmail(request.email());
        user.setUsername(request.username());
        user.setFullName(request.fullName());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        // Dang ky cong khai luon la STUDENT - INSTRUCTOR do Admin tao qua /users
        user.setRole(UserRole.STUDENT);
        // Khoa tai khoan cho den khi bam link xac thuc trong email (xem sendVerificationEmail) -
        // tai khoan cu (da active=true tu truoc, chua tung bi kiem tra cho nay) khong bi anh huong.
        user.setActive(false);

        UserEntity saved = userRepository.save(user);
        sendVerificationEmail(saved);

        return userMapper.toResponse(saved);
    }

    // ================= VERIFY EMAIL =================
    @Override
    @Transactional
    public void verifyEmail(String token) {

        UUID parsedToken;
        try {
            parsedToken = UUID.fromString(token);
        } catch (IllegalArgumentException e) {
            throw new AppException(ErrorCode.VERIFICATION_TOKEN_INVALID);
        }

        EmailVerificationTokenEntity verification = emailVerificationTokenRepository.findByToken(parsedToken)
                .orElseThrow(() -> new AppException(ErrorCode.VERIFICATION_TOKEN_INVALID));

        if (verification.getUsedAt() != null || verification.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new AppException(ErrorCode.VERIFICATION_TOKEN_INVALID);
        }

        UserEntity user = verification.getUser();
        user.setActive(true);
        userRepository.save(user);

        verification.setUsedAt(LocalDateTime.now());
        emailVerificationTokenRepository.save(verification);
    }

    // ================= LOGIN =================
    @Override
    @Transactional
    public AuthResponse login(LoginRequest request) {

        UserEntity user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new AppException(ErrorCode.WRONG_PASSWORD);
        }

        if (!user.getActive()) {
            throw new AppException(ErrorCode.ACCOUNT_NOT_VERIFIED);
        }
        if (user.getSuspended()) {
            throw new AppException(ErrorCode.ACCOUNT_SUSPENDED);
        }

        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        String accessToken = jwtService.generateAccessToken(user);
        RefreshTokenEntity refreshToken = createRefreshToken(user);

        return new AuthResponse(accessToken, refreshToken.getToken());
    }

    // ================= REFRESH (rotate) =================
    @Override
    @Transactional
    public AuthResponse refresh(String refreshToken) {

        RefreshTokenEntity oldToken = getValidRefreshToken(refreshToken);
        UserEntity user = oldToken.getUser();

        oldToken.setRevoked(true);

        String newAccessToken = jwtService.generateAccessToken(user);
        RefreshTokenEntity newRefreshToken = createRefreshToken(user);

        return new AuthResponse(newAccessToken, newRefreshToken.getToken());
    }

    // ================= LOGOUT =================
    @Override
    @Transactional
    public void logout(String refreshToken) {

        RefreshTokenEntity token = refreshTokenRepository.findByToken(refreshToken)
                .orElseThrow(() -> new AppException(ErrorCode.REFRESH_TOKEN_NOT_FOUND));

        token.setRevoked(true);
    }

    // ================= ME =================
    @Override
    @Transactional
    public UserResponse introspect() {

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof CustomUserPrincipal principal)) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }

        UserEntity user = userRepository.findByUsername(principal.getUsername())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        return userMapper.toResponse(user);
    }

    // ================= RESEND VERIFICATION (goi tu UserServiceImpl khi email thay doi) =================
    @Override
    @Transactional
    public void sendVerificationEmail(UUID userUuid) {
        UserEntity user = userRepository.findByUuid(userUuid)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        sendVerificationEmail(user);
    }

    // ================= HELPER =================

    private void sendVerificationEmail(UserEntity user) {
        EmailVerificationTokenEntity verification = new EmailVerificationTokenEntity();
        verification.setUser(user);
        verification.setExpiresAt(LocalDateTime.now().plusHours(EMAIL_VERIFICATION_TTL_HOURS));
        emailVerificationTokenRepository.save(verification);

        String verifyUrl = "%s/verify-email?token=%s".formatted(frontendBaseUrl, verification.getToken());

        try {
            String body = """
                    <p>Hi %s,</p>
                    <p>Thanks for signing up for Unideas. You're one step away from full access to our
                    course catalogue, lecture progress tracking, and certificates of completion.</p>
                    <p>Please confirm this is your email address by activating your account below.
                    This link will expire in %d hours.</p>"""
                    .formatted(user.getFullName(), EMAIL_VERIFICATION_TTL_HOURS);
            emailTemplateBuilder.send(mailSender, mailFrom, user.getEmail(),
                    "Activate your Unideas account",
                    "Confirm your email address", body, "Activate my account", verifyUrl);
        } catch (Exception e) {
            // Khong de loi SMTP (vd chua cau hinh that o local) lam dung ca luong dang ky - log lai
            // va tiep tuc, giong tinh than fail-gracefully da dung cho UrgencyServiceImpl/CheerEmailListener.
            log.error("Could not send verification email to user {}: {}", user.getId(), e.getMessage());
        }
    }

    private RefreshTokenEntity createRefreshToken(UserEntity user) {

        RefreshTokenEntity token = new RefreshTokenEntity();
        token.setUser(user);
        token.setToken(UUID.randomUUID().toString());
        token.setExpiryDate(LocalDateTime.now().plusDays(REFRESH_TOKEN_TTL_DAYS));
        token.setRevoked(false);

        return refreshTokenRepository.save(token);
    }

    private RefreshTokenEntity getValidRefreshToken(String refreshToken) {

        RefreshTokenEntity token = refreshTokenRepository.findByToken(refreshToken)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_REFRESH_TOKEN));

        if (token.isRevoked()) {
            throw new AppException(ErrorCode.REFRESH_REVOKED);
        }

        if (token.getExpiryDate().isBefore(LocalDateTime.now())) {
            throw new AppException(ErrorCode.REFRESH_TOKEN_EXPIRED);
        }

        return token;
    }
}

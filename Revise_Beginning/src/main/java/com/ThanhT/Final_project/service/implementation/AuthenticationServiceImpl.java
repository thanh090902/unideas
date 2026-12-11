package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CustomUserPrincipal;
import com.ThanhT.Final_project.config.JwtService;
import com.ThanhT.Final_project.dto.request.LoginRequest;
import com.ThanhT.Final_project.dto.request.RegisterRequest;
import com.ThanhT.Final_project.dto.response.AuthResponse;
import com.ThanhT.Final_project.dto.response.UserResponse;
import com.ThanhT.Final_project.entities.auth.RefreshTokenEntity;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.UserMapper;
import com.ThanhT.Final_project.repositories.auth.RefreshTokenRepository;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import com.ThanhT.Final_project.service.interfaces.AuthenticationService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthenticationServiceImpl implements AuthenticationService {

    PasswordEncoder passwordEncoder;
    UserRepository userRepository;
    RefreshTokenRepository refreshTokenRepository;
    UserMapper userMapper;
    JwtService jwtService;

    // Khop voi "refresh 7 ngay rotate" da chot trong tai lieu dac ta - khong can tunable qua env.
    private static final long REFRESH_TOKEN_TTL_DAYS = 7;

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

        UserEntity saved = userRepository.save(user);

        return userMapper.toResponse(saved);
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

    // ================= HELPER =================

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

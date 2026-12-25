package com.ThanhT.Final_project.service;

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
import com.ThanhT.Final_project.service.implementation.AuthenticationServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceImplTest {

    @Mock
    PasswordEncoder passwordEncoder;
    @Mock
    UserRepository userRepository;
    @Mock
    RefreshTokenRepository refreshTokenRepository;
    @Mock
    EmailVerificationTokenRepository emailVerificationTokenRepository;
    @Mock
    UserMapper userMapper;
    @Mock
    JwtService jwtService;
    @Mock
    EmailTemplateBuilder emailTemplateBuilder;

    @InjectMocks
    AuthenticationServiceImpl authenticationService;

    @Test
    void register_savesStudentWithHashedPassword_whenEmailAndUsernameAreFree() {
        RegisterRequest request = new RegisterRequest("new@unideas.dev", "newstudent", "password123", "New Student");

        when(userRepository.existsByEmail(request.email())).thenReturn(false);
        when(userRepository.existsByUsername(request.username())).thenReturn(false);
        when(passwordEncoder.encode(request.password())).thenReturn("hashed");
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userMapper.toResponse(any(UserEntity.class)))
                .thenReturn(new UserResponse(null, request.email(), request.username(), request.fullName(), null, UserRole.STUDENT, false, true, null, null));

        UserResponse response = authenticationService.register(request);

        assertThat(response.role()).isEqualTo(UserRole.STUDENT);
        verify(userRepository).save(argThat(u ->
                u.getPasswordHash().equals("hashed") && u.getRole() == UserRole.STUDENT && u.getActive()));
        verify(emailVerificationTokenRepository, never()).save(any(EmailVerificationTokenEntity.class));
        verify(emailTemplateBuilder, never()).send(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void register_throws_whenEmailAlreadyExists() {
        RegisterRequest request = new RegisterRequest("dup@unideas.dev", "dup", "password123", "Dup");
        when(userRepository.existsByEmail(request.email())).thenReturn(true);

        assertThatThrownBy(() -> authenticationService.register(request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_EXISTS));

        verify(userRepository, never()).save(any());
    }

    @Test
    void login_returnsTokenPair_whenPasswordMatches() {
        LoginRequest request = new LoginRequest("student1", "password123");

        UserEntity user = new UserEntity();
        user.setUsername("student1");
        user.setPasswordHash("hashed");
        user.setRole(UserRole.STUDENT);

        when(userRepository.findByUsername("student1")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed")).thenReturn(true);
        when(jwtService.generateAccessToken(user)).thenReturn("access-token");
        when(refreshTokenRepository.save(any(RefreshTokenEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse response = authenticationService.login(request);

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isNotBlank();
    }

    @Test
    void login_throwsWrongPassword_whenPasswordDoesNotMatch() {
        LoginRequest request = new LoginRequest("student1", "wrong-password");

        UserEntity user = new UserEntity();
        user.setUsername("student1");
        user.setPasswordHash("hashed");

        when(userRepository.findByUsername("student1")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "hashed")).thenReturn(false);

        assertThatThrownBy(() -> authenticationService.login(request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.WRONG_PASSWORD));
    }

    @Test
    void login_succeeds_evenWhenUserHasNotActivatedEmail() {
        // Registration no longer gates on email verification (active is no longer checked by login()) -
        // replacing the old ACCOUNT_NOT_VERIFIED test with one confirming active=false no longer blocks login.
        LoginRequest request = new LoginRequest("newstudent", "password123");

        UserEntity user = new UserEntity();
        user.setUsername("newstudent");
        user.setPasswordHash("hashed");
        user.setActive(false);

        when(userRepository.findByUsername("newstudent")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed")).thenReturn(true);
        when(jwtService.generateAccessToken(user)).thenReturn("access-token");
        when(refreshTokenRepository.save(any(RefreshTokenEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse response = authenticationService.login(request);

        assertThat(response.accessToken()).isEqualTo("access-token");
    }

    @Test
    void login_throwsAccountSuspended_whenUserIsSuspended() {
        LoginRequest request = new LoginRequest("instructor1", "password123");

        UserEntity user = new UserEntity();
        user.setUsername("instructor1");
        user.setPasswordHash("hashed");
        user.setSuspended(true);

        when(userRepository.findByUsername("instructor1")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed")).thenReturn(true);

        assertThatThrownBy(() -> authenticationService.login(request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.ACCOUNT_SUSPENDED));

        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void verifyEmail_activatesUser_andMarksTokenUsed_whenTokenIsValid() {
        UUID token = UUID.randomUUID();
        UserEntity user = new UserEntity();
        user.setActive(false);

        EmailVerificationTokenEntity verification = new EmailVerificationTokenEntity();
        verification.setToken(token);
        verification.setUser(user);
        verification.setExpiresAt(LocalDateTime.now().plusHours(1));

        when(emailVerificationTokenRepository.findByToken(token)).thenReturn(Optional.of(verification));

        authenticationService.verifyEmail(token.toString());

        assertThat(user.getActive()).isTrue();
        assertThat(verification.getUsedAt()).isNotNull();
        verify(userRepository).save(user);
        verify(emailVerificationTokenRepository).save(verification);
    }

    @Test
    void verifyEmail_throws_whenTokenExpired() {
        UUID token = UUID.randomUUID();
        EmailVerificationTokenEntity verification = new EmailVerificationTokenEntity();
        verification.setToken(token);
        verification.setUser(new UserEntity());
        verification.setExpiresAt(LocalDateTime.now().minusMinutes(1));

        when(emailVerificationTokenRepository.findByToken(token)).thenReturn(Optional.of(verification));

        assertThatThrownBy(() -> authenticationService.verifyEmail(token.toString()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.VERIFICATION_TOKEN_INVALID));
    }

    @Test
    void verifyEmail_throws_whenTokenAlreadyUsed() {
        UUID token = UUID.randomUUID();
        EmailVerificationTokenEntity verification = new EmailVerificationTokenEntity();
        verification.setToken(token);
        verification.setUser(new UserEntity());
        verification.setExpiresAt(LocalDateTime.now().plusHours(1));
        verification.setUsedAt(LocalDateTime.now().minusMinutes(5));

        when(emailVerificationTokenRepository.findByToken(token)).thenReturn(Optional.of(verification));

        assertThatThrownBy(() -> authenticationService.verifyEmail(token.toString()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.VERIFICATION_TOKEN_INVALID));
    }

    @Test
    void verifyEmail_throws_whenTokenDoesNotExist() {
        UUID token = UUID.randomUUID();
        when(emailVerificationTokenRepository.findByToken(token)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authenticationService.verifyEmail(token.toString()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.VERIFICATION_TOKEN_INVALID));
    }

    @Test
    void verifyEmail_throws_whenTokenIsNotAValidUuid() {
        assertThatThrownBy(() -> authenticationService.verifyEmail("not-a-uuid"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.VERIFICATION_TOKEN_INVALID));

        verifyNoInteractions(emailVerificationTokenRepository);
    }

    @Test
    void refresh_revokesOldTokenAndIssuesNewPair_whenTokenIsValid() {
        UserEntity user = new UserEntity();
        user.setUsername("student1");
        user.setRole(UserRole.STUDENT);

        RefreshTokenEntity oldToken = new RefreshTokenEntity();
        oldToken.setToken("old-token");
        oldToken.setUser(user);
        oldToken.setRevoked(false);
        oldToken.setExpiryDate(LocalDateTime.now().plusDays(1));

        when(refreshTokenRepository.findByToken("old-token")).thenReturn(Optional.of(oldToken));
        when(jwtService.generateAccessToken(user)).thenReturn("new-access-token");
        when(refreshTokenRepository.save(any(RefreshTokenEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse response = authenticationService.refresh("old-token");

        assertThat(oldToken.isRevoked()).isTrue();
        assertThat(response.accessToken()).isEqualTo("new-access-token");
    }

    @Test
    void refresh_throwsRefreshRevoked_whenTokenAlreadyRevoked() {
        RefreshTokenEntity revoked = new RefreshTokenEntity();
        revoked.setToken("revoked-token");
        revoked.setRevoked(true);

        when(refreshTokenRepository.findByToken("revoked-token")).thenReturn(Optional.of(revoked));

        assertThatThrownBy(() -> authenticationService.refresh("revoked-token"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.REFRESH_REVOKED));
    }

    @Test
    void refresh_throwsExpired_whenTokenPastExpiryDate() {
        RefreshTokenEntity expired = new RefreshTokenEntity();
        expired.setToken("expired-token");
        expired.setRevoked(false);
        expired.setExpiryDate(LocalDateTime.now().minusMinutes(1));

        when(refreshTokenRepository.findByToken("expired-token")).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> authenticationService.refresh("expired-token"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.REFRESH_TOKEN_EXPIRED));
    }
}

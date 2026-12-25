package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.JwtService;
import com.ThanhT.Final_project.dto.response.AuthResponse;
import com.ThanhT.Final_project.entities.auth.OAuthExchangeCodeEntity;
import com.ThanhT.Final_project.entities.auth.RefreshTokenEntity;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.enums.OAuthProvider;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.repositories.auth.OAuthAccountRepository;
import com.ThanhT.Final_project.repositories.auth.OAuthExchangeCodeRepository;
import com.ThanhT.Final_project.repositories.auth.RefreshTokenRepository;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import com.ThanhT.Final_project.service.implementation.OAuth2ServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

// Only tests the part that does NOT touch a real HTTP call to GitHub/Google (exchange(), buildAuthorizeUrl()) -
// completeLogin()/findOrCreateUser() need a real RestClient so they aren't unit tested here, following the
// precedent already set with AiModerationServiceImpl (no dedicated unit test yet for the part that calls the real Groq).
@ExtendWith(MockitoExtension.class)
class OAuth2ServiceImplTest {

    @Mock
    UserRepository userRepository;
    @Mock
    OAuthAccountRepository oAuthAccountRepository;
    @Mock
    OAuthExchangeCodeRepository oAuthExchangeCodeRepository;
    @Mock
    RefreshTokenRepository refreshTokenRepository;
    @Mock
    PasswordEncoder passwordEncoder;
    @Mock
    JwtService jwtService;

    OAuth2ServiceImpl oAuth2Service;

    @BeforeEach
    void setUp() {
        oAuth2Service = new OAuth2ServiceImpl(
                userRepository, oAuthAccountRepository, oAuthExchangeCodeRepository,
                refreshTokenRepository, passwordEncoder, jwtService
        );
        // @Value isn't injected by Spring outside of a context - set it directly via reflection, the
        // same way CoursePostServiceImplTest.setSlaMinutes() does for slaMinutes.
        setField("githubClientId", "test-github-client-id");
        setField("googleClientId", "test-google-client-id");
        setField("backendBaseUrl", "http://localhost:8080/api/v1");
    }

    private void setField(String name, String value) {
        try {
            var field = OAuth2ServiceImpl.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(oAuth2Service, value);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void buildAuthorizeUrl_includesClientIdRedirectUriAndState_forGithub() {
        String url = oAuth2Service.buildAuthorizeUrl(OAuthProvider.GITHUB, "state-123");

        assertThat(url).startsWith("https://github.com/login/oauth/authorize?");
        assertThat(url).contains("state=state-123");
        assertThat(url).contains("redirect_uri=");
    }

    @Test
    void buildAuthorizeUrl_includesClientIdRedirectUriAndState_forGoogle() {
        String url = oAuth2Service.buildAuthorizeUrl(OAuthProvider.GOOGLE, "state-456");

        assertThat(url).startsWith("https://accounts.google.com/o/oauth2/v2/auth?");
        assertThat(url).contains("state=state-456");
        assertThat(url).contains("response_type=code");
    }

    @Test
    void exchange_returnsTokenPair_andMarksCodeUsed_whenCodeIsValid() {
        UUID code = UUID.randomUUID();
        UserEntity user = new UserEntity();
        user.setId(1L);

        OAuthExchangeCodeEntity exchangeEntity = new OAuthExchangeCodeEntity();
        exchangeEntity.setCode(code);
        exchangeEntity.setUser(user);
        exchangeEntity.setExpiresAt(LocalDateTime.now().plusMinutes(1));

        when(oAuthExchangeCodeRepository.findByCode(code)).thenReturn(Optional.of(exchangeEntity));
        when(jwtService.generateAccessToken(user)).thenReturn("access-token");
        when(refreshTokenRepository.save(any(RefreshTokenEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse response = oAuth2Service.exchange(code.toString());

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(exchangeEntity.getUsedAt()).isNotNull();
        verify(oAuthExchangeCodeRepository).save(exchangeEntity);
    }

    @Test
    void exchange_throws_whenCodeIsNotAValidUuid() {
        assertThatThrownBy(() -> oAuth2Service.exchange("not-a-uuid"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.OAUTH2_EXCHANGE_CODE_INVALID));

        verifyNoInteractions(oAuthExchangeCodeRepository);
    }

    @Test
    void exchange_throws_whenCodeDoesNotExist() {
        UUID code = UUID.randomUUID();
        when(oAuthExchangeCodeRepository.findByCode(code)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> oAuth2Service.exchange(code.toString()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.OAUTH2_EXCHANGE_CODE_INVALID));
    }

    @Test
    void exchange_throws_whenCodeAlreadyUsed() {
        UUID code = UUID.randomUUID();
        OAuthExchangeCodeEntity exchangeEntity = new OAuthExchangeCodeEntity();
        exchangeEntity.setCode(code);
        exchangeEntity.setUser(new UserEntity());
        exchangeEntity.setExpiresAt(LocalDateTime.now().plusMinutes(1));
        exchangeEntity.setUsedAt(LocalDateTime.now().minusSeconds(1));

        when(oAuthExchangeCodeRepository.findByCode(code)).thenReturn(Optional.of(exchangeEntity));

        assertThatThrownBy(() -> oAuth2Service.exchange(code.toString()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.OAUTH2_EXCHANGE_CODE_INVALID));
    }

    @Test
    void exchange_throws_whenCodeExpired() {
        UUID code = UUID.randomUUID();
        OAuthExchangeCodeEntity exchangeEntity = new OAuthExchangeCodeEntity();
        exchangeEntity.setCode(code);
        exchangeEntity.setUser(new UserEntity());
        exchangeEntity.setExpiresAt(LocalDateTime.now().minusSeconds(1));

        when(oAuthExchangeCodeRepository.findByCode(code)).thenReturn(Optional.of(exchangeEntity));

        assertThatThrownBy(() -> oAuth2Service.exchange(code.toString()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.OAUTH2_EXCHANGE_CODE_INVALID));
    }
}

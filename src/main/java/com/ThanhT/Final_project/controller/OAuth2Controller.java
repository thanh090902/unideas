package com.ThanhT.Final_project.controller;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.dto.request.OAuthExchangeRequest;
import com.ThanhT.Final_project.dto.response.AuthResponse;
import com.ThanhT.Final_project.enums.OAuthProvider;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.service.interfaces.OAuth2Service;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.UUID;

// OAuth2 login keeps the stateless JWT architecture intact (see SecurityConfig: STATELESS, no
// UserDetailsServiceAutoConfiguration) - does not use Spring Security's default oauth2Login()
// (which relies on HttpSession). The state cookie here is ONLY used as a temporary CSRF guard
// during the redirect, not a login session - see OAuth2ServiceImpl for the full flow.
@RestController
@RequestMapping("/auth/oauth2")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OAuth2Controller {

    OAuth2Service oAuth2Service;

    @Value("${app.frontend-base-url}")
    @NonFinal
    String frontendBaseUrl;

    private static final String STATE_COOKIE_NAME = "oauth2_state";
    private static final int STATE_COOKIE_MAX_AGE_SECONDS = 5 * 60;

    // ================= START (public) =================
    @GetMapping("/{provider}/start")
    public ResponseEntity<Void> start(@PathVariable String provider, HttpServletResponse response) {
        OAuthProvider parsedProvider = parseProvider(provider);

        String state = UUID.randomUUID().toString();
        Cookie stateCookie = new Cookie(STATE_COOKIE_NAME, state);
        stateCookie.setHttpOnly(true);
        stateCookie.setPath("/");
        stateCookie.setMaxAge(STATE_COOKIE_MAX_AGE_SECONDS);
        response.addCookie(stateCookie);

        String authorizeUrl = oAuth2Service.buildAuthorizeUrl(parsedProvider, state);
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(authorizeUrl)).build();
    }

    // ================= CALLBACK (public) =================
    @GetMapping("/{provider}/callback")
    public ResponseEntity<Void> callback(
            @PathVariable String provider,
            @RequestParam String code,
            @RequestParam(required = false) String state,
            @CookieValue(name = STATE_COOKIE_NAME, required = false) String stateCookie,
            HttpServletResponse response
    ) {
        OAuthProvider parsedProvider = parseProvider(provider);

        if (state == null || stateCookie == null || !state.equals(stateCookie)) {
            throw new AppException(ErrorCode.OAUTH2_STATE_INVALID);
        }

        // Done using the state for this login attempt - delete the cookie right away, don't let it live longer than necessary.
        Cookie expiredCookie = new Cookie(STATE_COOKIE_NAME, "");
        expiredCookie.setPath("/");
        expiredCookie.setMaxAge(0);
        response.addCookie(expiredCookie);

        String exchangeCode = oAuth2Service.completeLogin(parsedProvider, code);

        // Only put a short-lived, single-use exchange code on the URL, NEVER the real accessToken/refreshToken
        // - see OAuth2ServiceImpl.exchange() and the POST /auth/oauth2/exchange endpoint below.
        String redirectUrl = "%s/auth/callback?code=%s".formatted(frontendBaseUrl, exchangeCode);
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(redirectUrl)).build();
    }

    // ================= EXCHANGE (public) =================
    @PostMapping("/exchange")
    public ApiResponse<AuthResponse> exchange(
            @RequestBody @Valid OAuthExchangeRequest request,
            HttpServletRequest http
    ) {
        return ApiResponse.<AuthResponse>builder()
                .result(oAuth2Service.exchange(request.code()))
                .message("Login via OAuth2 successfully")
                .path(http.getRequestURI())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    private OAuthProvider parseProvider(String provider) {
        try {
            return OAuthProvider.valueOf(provider.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new AppException(ErrorCode.OAUTH2_PROVIDER_ERROR);
        }
    }
}

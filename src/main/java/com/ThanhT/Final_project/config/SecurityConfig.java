package com.ThanhT.Final_project.config;

import com.ThanhT.Final_project.dto.ApiResponse;
import com.ThanhT.Final_project.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.ObjectMapper;

import java.util.Arrays;
import java.util.List;

import static org.springframework.security.config.http.SessionCreationPolicy.STATELESS;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    // List of frontend domains allowed to call the API, comma-separated - localhost for dev, the
    // real Vercel domain for production (see DEPLOY.md). Not hardcoded so changing the domain
    // doesn't require a code change.
    @Value("${app.cors.allowed-origins}")
    private String corsAllowedOrigins;

    private static final String[] PUBLIC = {
            "/auth/register",
            "/auth/verify-email",
            "/auth/login",
            "/auth/refresh",
            "/auth/web3/nonce",
            "/auth/web3/verify",
            "/auth/oauth2/*/start",
            "/auth/oauth2/*/callback",
            "/auth/oauth2/exchange",
            "/payments/webhook/stripe",
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/health",
            // The HTTP handshake layer doesn't carry the JWT (only the STOMP CONNECT frame carries
            // it, see StompAuthChannelInterceptor) - skip Spring Security here and authenticate
            // separately at the STOMP layer.
            "/ws/**"
    };

    // Only allow GET on these routes - POST/PATCH still require login + role (see CourseController/CategoryController).
    private static final String[] PUBLIC_GET = {
            "/courses",
            "/courses/*",
            "/courses/*/ratings",
            "/courses/*/ratings/summary",
            "/categories",
            "/users/instructors",
            "/certificates/verify"
    };

    /**
     * By default, Spring Security returns 403 for both the not-logged-in case and the
     * insufficient-permission case. Force a proper 401 (UNAUTHENTICATED) when the token is
     * missing/invalid, and keep 403 (FORBIDDEN, see GlobalExceptionHandler.handleAccessDenied)
     * only for the case where the user is logged in but lacks permission - matching the
     * ErrorCode semantics already declared.
     */
    @Bean
    public AuthenticationEntryPoint authenticationEntryPoint(ObjectMapper objectMapper) {
        return (request, response, authException) -> {
            ErrorCode error = ErrorCode.UNAUTHENTICATED;

            response.setStatus(error.getStatus().value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);

            objectMapper.writeValue(response.getWriter(), ApiResponse.builder()
                    .code(error.getCode())
                    .message(error.getMessage())
                    .path(request.getRequestURI())
                    .timestamp(System.currentTimeMillis())
                    .build());
        };
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Argon2 - recommended (winner of the Password Hashing Competition)
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration config = new CorsConfiguration();

        config.setAllowedOrigins(Arrays.stream(corsAllowedOrigins.split(",")).map(String::trim).toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);

        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, AuthenticationEntryPoint authenticationEntryPoint) throws Exception {

        http.csrf(csrf -> csrf.disable());

        http.authorizeHttpRequests(auth -> auth
                .requestMatchers(PUBLIC).permitAll()
                .requestMatchers(HttpMethod.GET, PUBLIC_GET).permitAll()
                .anyRequest().authenticated()
        );

        http.exceptionHandling(handler -> handler.authenticationEntryPoint(authenticationEntryPoint));

        http.sessionManagement(session -> session.sessionCreationPolicy(STATELESS));

        http.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}

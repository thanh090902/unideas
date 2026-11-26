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

    // Danh sach domain frontend duoc goi API, phan cach boi dau phay - localhost cho dev, domain
    // Vercel that cho production (xem DEPLOY.md). Khong hardcode de doi domain khong can sua code.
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
            // Handshake HTTP layer khong mang JWT (STOMP CONNECT frame moi mang, xem
            // StompAuthChannelInterceptor) - bo qua Spring Security o day, tu xac thuc rieng o tang STOMP.
            "/ws/**"
    };

    // Chi cho phep GET tren cac route nay - POST/PATCH van yeu cau dang nhap + role (xem CourseController/CategoryController).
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
     * Mac dinh Spring Security tra 403 cho ca truong hop chua dang nhap lan khong du quyen.
     * Ep tra dung 401 (UNAUTHENTICATED) khi thieu/sai token, giu 403 (FORBIDDEN, xem
     * GlobalExceptionHandler.handleAccessDenied) rieng cho truong hop da dang nhap nhung
     * khong du quyen - dung ngu nghia ErrorCode da khai bao.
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

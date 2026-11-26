package com.example.revise.config;

import com.example.revise.dto.ApiResponse;
import com.example.revise.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.security.config.http.SessionCreationPolicy.STATELESS;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    // Chi 3 route public o Module 1 - them route moi (course, cart...) thi bo sung sau,
    // khong khai bao truoc cho domain chua ton tai.
    private static final String[] PUBLIC = {
            "/auth/register",
            "/auth/login",
            "/auth/refresh",
    };

    // CHUA them CORS o buoc nay: Revise hien chua co frontend goi vao, them CORS luc nay la
    // cau hinh cho 1 nhu cau chua ton tai. Se bo sung dung luc can (xem CLAUDE.md: khong thiet
    // ke cho yeu cau gia dinh trong tuong lai).

    /**
     * Mac dinh Spring Security tra 403 cho CA 2 truong hop: chua dang nhap VA khong du quyen.
     * Ep tra dung 401 (UNAUTHENTICATED) khi thieu/sai token, giu 403 (FORBIDDEN, xem
     * GlobalExceptionHandler.handleAccessDenied) rieng cho truong hop da dang nhap nhung
     * khong du quyen - dung ngu nghia ErrorCode da khai bao, khong gop chung 2 truong hop.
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
        // Argon2 - thang Password Hashing Competition, chong brute-force GPU tot hon
        // MD5/SHA/bcrypt doi cu (xem CLAUDE.md muc 4).
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, AuthenticationEntryPoint authenticationEntryPoint) throws Exception {

        http.csrf(csrf -> csrf.disable());

        http.authorizeHttpRequests(auth -> auth
                .requestMatchers(PUBLIC).permitAll()
                .anyRequest().authenticated()
        );

        http.exceptionHandling(handler -> handler.authenticationEntryPoint(authenticationEntryPoint));

        http.sessionManagement(session -> session.sessionCreationPolicy(STATELESS));

        http.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}

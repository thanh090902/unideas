package com.ThanhT.Final_project.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Ma loi danh theo domain (xem muc "Quy uoc code" trong tai lieu dac ta):
 * 1000=validation, 2000=user, 3000=auth, 4000=token,
 * 5000=course, 6000=cart, 7000=order, 8000=payment, 9000=certificate, 10000=urgency.
 */
@Getter
@AllArgsConstructor
public enum ErrorCode {

    // ===== SYSTEM =====
    UNCATEGORIZED(9999, "Uncategorized error", HttpStatus.INTERNAL_SERVER_ERROR),

    // ===== VALIDATION (1000) =====
    INVALID_INPUT(1001, "Invalid input", HttpStatus.BAD_REQUEST),

    // ===== USER (2000) =====
    USER_NOT_FOUND(2001, "User not found", HttpStatus.NOT_FOUND),
    EMAIL_ALREADY_EXISTS(2002, "Email already exists", HttpStatus.BAD_REQUEST),
    USERNAME_ALREADY_EXISTS(2003, "Username already exists", HttpStatus.BAD_REQUEST),
    WRONG_PASSWORD(2004, "Wrong password", HttpStatus.BAD_REQUEST),

    // ===== AUTH (3000) =====
    UNAUTHENTICATED(3001, "Unauthenticated", HttpStatus.UNAUTHORIZED),
    FORBIDDEN(3002, "Access denied", HttpStatus.FORBIDDEN),

    // ===== TOKEN (4000) =====
    INVALID_REFRESH_TOKEN(4001, "Invalid refresh token", HttpStatus.UNAUTHORIZED),
    REFRESH_TOKEN_EXPIRED(4002, "Refresh token expired", HttpStatus.UNAUTHORIZED),
    REFRESH_TOKEN_NOT_FOUND(4003, "Refresh token not found", HttpStatus.UNAUTHORIZED),
    REFRESH_REVOKED(4004, "Refresh token has been revoked", HttpStatus.UNAUTHORIZED),
    ;

    private final int code;
    private final String message;
    private final HttpStatus status;
}

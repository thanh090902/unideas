package com.ThanhT.Final_project.exception;

import com.ThanhT.Final_project.dto.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // ===== CUSTOM =====
    @ExceptionHandler(AppException.class)
    public ResponseEntity<ApiResponse<?>> handleAppException(
            AppException ex,
            HttpServletRequest request
    ) {
        ErrorCode error = ex.getErrorCode();

        return ResponseEntity.status(error.getStatus())
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiResponse.builder()
                        .code(error.getCode())
                        .message(error.getMessage())
                        .path(request.getRequestURI())
                        .timestamp(System.currentTimeMillis())
                        .build());
    }

    // ===== VALIDATION =====
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<?>> handleValidation(
            MethodArgumentNotValidException ex,
            HttpServletRequest request
    ) {
        String message = ex.getFieldError() != null
                ? ex.getFieldError().getDefaultMessage()
                : ErrorCode.INVALID_INPUT.getMessage();

        return ResponseEntity.status(ErrorCode.INVALID_INPUT.getStatus())
                .body(ApiResponse.builder()
                        .code(ErrorCode.INVALID_INPUT.getCode())
                        .message(message)
                        .path(request.getRequestURI())
                        .timestamp(System.currentTimeMillis())
                        .build());
    }

    // ===== FORBIDDEN =====
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<?>> handleAccessDenied(HttpServletRequest request) {

        ErrorCode error = ErrorCode.FORBIDDEN;

        return ResponseEntity.status(error.getStatus())
                .body(ApiResponse.builder()
                        .code(error.getCode())
                        .message(error.getMessage())
                        .path(request.getRequestURI())
                        .timestamp(System.currentTimeMillis())
                        .build());
    }

    // ===== UNKNOWN =====
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<?>> handleUnknown(
            Exception ex,
            HttpServletRequest request
    ) {
        ErrorCode error = ErrorCode.UNCATEGORIZED;

        // Khong bao gio tra ex.getMessage() cho client - co the lo chi tiet ha tang noi bo
        // (vd chuoi loi AWS credential chain). Log day du o server, client chi thay thong diep chung.
        log.error("Unhandled exception at {}", request.getRequestURI(), ex);

        return ResponseEntity.status(error.getStatus())
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiResponse.builder()
                        .code(error.getCode())
                        .message(error.getMessage())
                        .path(request.getRequestURI())
                        .timestamp(System.currentTimeMillis())
                        .build());
    }
}

package com.example.revise.exception;

import lombok.Getter;

// Moi loi nghiep vu phai throw qua day - khong throw RuntimeException tran (xem CLAUDE.md muc 3).
// GlobalExceptionHandler bat đung 1 cho class nay, xu ly tap trung, khong rai .catch() rai rac.
@Getter
public class AppException extends RuntimeException {
    private final ErrorCode errorCode;

    public AppException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }
}

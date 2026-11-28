package com.ThanhT.Final_project.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Ma loi danh theo domain (xem muc "Quy uoc code" trong tai lieu dac ta):
 * 1000=validation, 2000=user, 3000=auth, 4000=token,
 * 5000=course, 6000=cart, 7000=order, 8000=payment, 9000=certificate, 10000=urgency, 11000=quiz/exam.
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
    USER_ROLE_NOT_ALLOWED(2005, "Role must be INSTRUCTOR or ADMIN - use /auth/register for STUDENT accounts", HttpStatus.BAD_REQUEST),
    ACCOUNT_SUSPENDED(2006, "Your account has been suspended", HttpStatus.FORBIDDEN),
    CANNOT_SUSPEND_SELF(2007, "You cannot suspend your own account", HttpStatus.BAD_REQUEST),

    // ===== AUTH (3000) =====
    UNAUTHENTICATED(3001, "Unauthenticated", HttpStatus.UNAUTHORIZED),
    FORBIDDEN(3002, "Access denied", HttpStatus.FORBIDDEN),
    WALLET_ALREADY_LINKED(3003, "This wallet address is already linked to another account", HttpStatus.BAD_REQUEST),
    WALLET_NONCE_NOT_FOUND(3004, "Request a nonce before verifying", HttpStatus.BAD_REQUEST),
    WALLET_NONCE_EXPIRED(3005, "Nonce expired, request a new one", HttpStatus.BAD_REQUEST),
    WALLET_INVALID_SIGNATURE(3006, "Signature does not match the wallet address", HttpStatus.BAD_REQUEST),
    WALLET_NOT_FOUND(3007, "No verified account is linked to this wallet", HttpStatus.NOT_FOUND),
    ACCOUNT_NOT_VERIFIED(3008, "Please verify your email before logging in", HttpStatus.FORBIDDEN),
    VERIFICATION_TOKEN_INVALID(3009, "Invalid or expired verification link", HttpStatus.BAD_REQUEST),
    OAUTH2_PROVIDER_ERROR(3010, "Could not complete login with this provider", HttpStatus.BAD_GATEWAY),
    OAUTH2_STATE_INVALID(3011, "Invalid or expired login attempt, please try again", HttpStatus.BAD_REQUEST),
    OAUTH2_EXCHANGE_CODE_INVALID(3012, "Invalid or expired login code", HttpStatus.BAD_REQUEST),

    // ===== TOKEN (4000) =====
    INVALID_REFRESH_TOKEN(4001, "Invalid refresh token", HttpStatus.UNAUTHORIZED),
    REFRESH_TOKEN_EXPIRED(4002, "Refresh token expired", HttpStatus.UNAUTHORIZED),
    REFRESH_TOKEN_NOT_FOUND(4003, "Refresh token not found", HttpStatus.UNAUTHORIZED),
    REFRESH_REVOKED(4004, "Refresh token has been revoked", HttpStatus.UNAUTHORIZED),

    // ===== COURSE (5000) =====
    CATEGORY_NOT_FOUND(5001, "Category not found", HttpStatus.NOT_FOUND),
    CATEGORY_ALREADY_EXISTS(5002, "Category already exists", HttpStatus.BAD_REQUEST),
    COURSE_NOT_FOUND(5003, "Course not found", HttpStatus.NOT_FOUND),
    COURSE_NOT_OWNER(5004, "You do not own this course", HttpStatus.FORBIDDEN),
    COURSE_ALREADY_PUBLISHED(5005, "Course is already published", HttpStatus.BAD_REQUEST),
    VIDEO_NOT_FOUND(5006, "Video not found", HttpStatus.NOT_FOUND),
    VIDEO_NOT_READY(5007, "Video is not ready for playback", HttpStatus.BAD_REQUEST),
    COURSE_NOT_FREE(5008, "Course is not free, checkout via cart is required", HttpStatus.BAD_REQUEST),
    ALREADY_ENROLLED(5009, "Already enrolled in this course", HttpStatus.BAD_REQUEST),
    NOT_ENROLLED(5010, "You are not enrolled in this course", HttpStatus.FORBIDDEN),
    VIDEO_LOCKED(5011, "Complete the quiz for a previous lecture before watching this one", HttpStatus.FORBIDDEN),
    CHEER_NOT_ALLOWED(5012, "Only the course instructor or an admin can send a cheer", HttpStatus.FORBIDDEN),
    CATEGORY_IN_USE(5013, "Category is used by one or more courses", HttpStatus.BAD_REQUEST),
    COURSE_NOT_PUBLISHED(5014, "Course is not published", HttpStatus.BAD_REQUEST),
    COURSE_ALREADY_ARCHIVED(5015, "Course is already archived", HttpStatus.BAD_REQUEST),
    COURSE_NOT_ARCHIVED(5016, "Course is not archived", HttpStatus.BAD_REQUEST),

    // ===== CART (6000) =====
    CART_EMPTY(6001, "Cart is empty", HttpStatus.BAD_REQUEST),
    COURSE_ALREADY_IN_CART(6002, "Course is already in cart", HttpStatus.BAD_REQUEST),
    COURSE_ALREADY_OWNED(6003, "You already own this course", HttpStatus.BAD_REQUEST),
    CANNOT_ADD_FREE_COURSE_TO_CART(6004, "Free course cannot be added to cart, enroll directly instead", HttpStatus.BAD_REQUEST),
    CART_ITEM_NOT_FOUND(6005, "Cart item not found", HttpStatus.NOT_FOUND),

    // ===== ORDER (7000) =====
    ORDER_NOT_FOUND(7001, "Order not found", HttpStatus.NOT_FOUND),
    ORDER_NOT_OWNER(7002, "You do not own this order", HttpStatus.FORBIDDEN),

    // ===== PAYMENT (8000) =====
    PAYMENT_PROVIDER_ERROR(8001, "Payment provider error", HttpStatus.BAD_GATEWAY),
    INVALID_WEBHOOK_SIGNATURE(8002, "Invalid webhook signature", HttpStatus.BAD_REQUEST),

    // ===== CERTIFICATE (9000) =====
    CERTIFICATE_NOT_FOUND(9001, "Certificate not found", HttpStatus.NOT_FOUND),
    CERTIFICATE_RETRY_NOT_ALLOWED(9002, "Only a failed certificate can be retried", HttpStatus.BAD_REQUEST),

    // ===== ASSESSMENT: QUIZ / EXAM (11000) =====
    QUIZ_NOT_FOUND(11001, "This video does not have a quiz yet", HttpStatus.NOT_FOUND),
    QUIZ_ANSWER_MISMATCH(11002, "Answers must cover exactly the quiz questions", HttpStatus.BAD_REQUEST),
    QUIZ_VIDEO_NOT_WATCHED(11003, "Finish watching this lecture before submitting its quiz", HttpStatus.FORBIDDEN),
    EXAM_NOT_FOUND(11004, "Exam not found", HttpStatus.NOT_FOUND),
    EXAM_NOT_ENOUGH_QUESTIONS(11005, "Question bank must have more questions than questionsPerAttempt", HttpStatus.BAD_REQUEST),
    EXAM_ATTEMPT_NOT_FOUND(11006, "Exam attempt not found", HttpStatus.NOT_FOUND),
    EXAM_ATTEMPT_ACCESS_DENIED(11007, "This exam attempt does not belong to you", HttpStatus.FORBIDDEN),
    EXAM_ATTEMPT_IN_PROGRESS(11008, "You already have an attempt in progress for this exam", HttpStatus.BAD_REQUEST),
    EXAM_MAX_ATTEMPTS_REACHED(11009, "You have used all allowed attempts for this exam", HttpStatus.BAD_REQUEST),
    EXAM_ATTEMPT_NOT_IN_PROGRESS(11010, "This exam attempt is no longer in progress", HttpStatus.BAD_REQUEST),
    EXAM_ATTEMPT_EXPIRED(11011, "Time is up for this exam attempt", HttpStatus.BAD_REQUEST),
    EXAM_ALL_QUESTIONS_ANSWERED(11012, "All questions have already been answered, submit the attempt instead", HttpStatus.BAD_REQUEST),

    // ===== URGENCY (10000) =====
    URGENCY_ESCALATION_NOT_FOUND(10001, "Urgency escalation not found", HttpStatus.NOT_FOUND),
    URGENCY_NOT_OWNER(10002, "You are not the instructor for this alert", HttpStatus.FORBIDDEN),
    URGENCY_ALREADY_ACKNOWLEDGED(10003, "This alert has already been acknowledged", HttpStatus.BAD_REQUEST),

    // ===== DISCUSSION (12000) =====
    POST_NOT_FOUND(12001, "Post not found", HttpStatus.NOT_FOUND),
    POST_MODERATE_NOT_ALLOWED(12002, "Only the course instructor or an admin can moderate this post", HttpStatus.FORBIDDEN),
    COMMENT_NOT_FOUND(12003, "Comment not found", HttpStatus.NOT_FOUND),
    REPLY_TO_REPLY_NOT_ALLOWED(12004, "Replies can only be made to a top-level comment", HttpStatus.BAD_REQUEST),
    INVALID_ATTACHMENT_TYPE(12005, "Only image attachments are allowed", HttpStatus.BAD_REQUEST),

    // ===== REACTION (13000) =====
    REACTION_NOT_FOUND(13001, "You have not reacted to this yet", HttpStatus.NOT_FOUND),

    // ===== NOTIFICATION (14000) =====
    NOTIFICATION_NOT_FOUND(14001, "Notification not found", HttpStatus.NOT_FOUND),

    // ===== RATING (15000) =====
    RATING_COURSE_NOT_COMPLETED(15001, "You can rate a course only after completing it", HttpStatus.FORBIDDEN),
    ;

    private final int code;
    private final String message;
    private final HttpStatus status;
}

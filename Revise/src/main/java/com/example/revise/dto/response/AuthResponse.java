package com.example.revise.dto.response;

public record AuthResponse(
        String accessToken,
        String refreshToken
) {
}

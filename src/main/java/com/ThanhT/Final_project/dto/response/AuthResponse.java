package com.ThanhT.Final_project.dto.response;

public record AuthResponse(
        String accessToken,
        String refreshToken
) {
}

package com.boilerplate.app.module.auth.dto;

public record AuthResponse(
        String tokenType,
        String accessToken,
        String refreshToken,
        long expiresInSeconds,
        UserProfileResponse user
) {}

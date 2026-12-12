package com.muster.mieterstrom.auth.api;

public record AuthTokens(
        String accessToken, int expiresInSeconds, String refreshToken, long refreshTokenMaxAgeSeconds) {}

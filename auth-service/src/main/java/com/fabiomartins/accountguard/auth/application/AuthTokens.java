package com.fabiomartins.accountguard.auth.application;

public record AuthTokens(
        String accessToken,
        String refreshToken,
        long expiresInSeconds
) {
}

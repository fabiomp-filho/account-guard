package com.fabiomartins.accountguard.bff.infrastructure.client;

/**
 * Token response from auth-service. Never sent to the browser.
 */
public record AuthTokens(
        String accessToken,
        String refreshToken,
        long expiresIn
) {
}

package com.fabiomartins.accountguard.auth.api.dto;

import com.fabiomartins.accountguard.auth.application.AuthTokens;

public record TokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn
) {

    private static final String BEARER = "Bearer";

    public static TokenResponse from(AuthTokens tokens) {
        return new TokenResponse(tokens.accessToken(), tokens.refreshToken(), BEARER, tokens.expiresInSeconds());
    }
}

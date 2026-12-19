package com.fabiomartins.accountguard.bff.infrastructure.session;

import com.fabiomartins.accountguard.bff.infrastructure.client.AuthTokens;

import java.io.Serial;
import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;

/**
 * Tokens kept in the server-side session (Redis). The browser only holds the session cookie.
 */
public record TokenSession(
        String accessToken,
        String refreshToken,
        Instant accessTokenExpiresAt
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static TokenSession from(AuthTokens tokens, Instant now) {
        return new TokenSession(tokens.accessToken(), tokens.refreshToken(), now.plusSeconds(tokens.expiresIn()));
    }

    public boolean expiresWithin(Duration margin, Instant now) {
        return !now.plus(margin).isBefore(accessTokenExpiresAt);
    }
}

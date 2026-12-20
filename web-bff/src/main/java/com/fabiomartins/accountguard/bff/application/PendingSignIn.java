package com.fabiomartins.accountguard.bff.application;

import com.fabiomartins.accountguard.bff.infrastructure.client.UserProfile;
import com.fabiomartins.accountguard.bff.infrastructure.session.TokenSession;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/**
 * A sign-in whose password was right but that still needs the emailed code.
 * Kept in the server-side session; the browser holds nothing but the session cookie.
 *
 * @param codeHash     SHA-256 of salt and code; the code itself is never stored
 * @param attemptsLeft wrong codes allowed before the sign-in is discarded
 */
public record PendingSignIn(
        UserProfile profile,
        TokenSession tokens,
        UUID deviceId,
        String deviceToken,
        byte[] codeSalt,
        byte[] codeHash,
        Instant expiresAt,
        int attemptsLeft
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public PendingSignIn withOneAttemptLess() {
        return new PendingSignIn(profile, tokens, deviceId, deviceToken, codeSalt, codeHash, expiresAt, attemptsLeft - 1);
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }
}

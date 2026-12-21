package com.fabiomartins.accountguard.auth.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

/**
 * Published to {@code account.sessions-revoked} after every refresh token of a user was
 * revoked; web-bff ends the user's browser sessions.
 *
 * @param reason {@code PASSWORD_CHANGED} or {@code SIGN_OUT_EVERYWHERE}
 */
public record SessionsRevokedEvent(
        UUID eventId,
        UUID userId,
        String reason,
        Instant occurredAt
) {
}

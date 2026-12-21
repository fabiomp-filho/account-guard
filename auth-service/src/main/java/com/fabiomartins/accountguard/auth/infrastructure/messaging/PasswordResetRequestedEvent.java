package com.fabiomartins.accountguard.auth.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

/**
 * Published to {@code account.password-reset-requested}; notification-service emails the link.
 * The token travels only on the internal network; auth-service keeps only its hash.
 */
public record PasswordResetRequestedEvent(
        UUID eventId,
        String email,
        String displayName,
        String resetToken,
        Instant expiresAt
) {
}

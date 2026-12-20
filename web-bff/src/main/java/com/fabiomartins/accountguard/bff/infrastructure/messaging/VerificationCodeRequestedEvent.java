package com.fabiomartins.accountguard.bff.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

/**
 * Published to {@code notification.verification-code-requested}; notification-service emails it.
 * The code travels only on the internal network and is valid for a few minutes.
 */
public record VerificationCodeRequestedEvent(
        UUID eventId,
        String email,
        String displayName,
        String code,
        Instant expiresAt
) {
}

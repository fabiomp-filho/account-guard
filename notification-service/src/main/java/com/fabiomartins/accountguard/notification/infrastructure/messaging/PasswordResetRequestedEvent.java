package com.fabiomartins.accountguard.notification.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

/** Local copy of the event published by auth-service. */
public record PasswordResetRequestedEvent(
        UUID eventId,
        String email,
        String displayName,
        String resetToken,
        Instant expiresAt
) {
}

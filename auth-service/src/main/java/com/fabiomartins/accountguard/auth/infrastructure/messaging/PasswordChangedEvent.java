package com.fabiomartins.accountguard.auth.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

/** Published to {@code account.password-changed}; notification-service tells the owner. */
public record PasswordChangedEvent(
        UUID eventId,
        UUID userId,
        String email,
        String displayName,
        Instant occurredAt
) {
}

package com.fabiomartins.accountguard.notification.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

/** Local copy of the event published by auth-service. */
public record PasswordChangedEvent(
        UUID eventId,
        UUID userId,
        String email,
        String displayName,
        Instant occurredAt
) {
}

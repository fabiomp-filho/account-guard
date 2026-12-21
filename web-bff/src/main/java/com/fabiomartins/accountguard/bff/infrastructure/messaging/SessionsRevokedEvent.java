package com.fabiomartins.accountguard.bff.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

/** Local copy of the event published by auth-service. */
public record SessionsRevokedEvent(
        UUID eventId,
        UUID userId,
        String reason,
        Instant occurredAt
) {
}

package com.fabiomartins.accountguard.risk.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

/**
 * Local copy of the event published by auth-service.
 * Unknown fields are ignored, so the producer can add fields without breaking this consumer.
 */
public record LoginSucceededEvent(
        UUID eventId,
        UUID userId,
        String email,
        String deviceId,
        String ipAddress,
        String userAgent,
        Instant occurredAt
) {
}

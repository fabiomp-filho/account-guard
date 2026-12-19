package com.fabiomartins.accountguard.auth.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

/**
 * Public contract published to {@code auth.login-succeeded}.
 * Consumers keep their own copy of this record instead of sharing a library,
 * so each service can evolve independently.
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

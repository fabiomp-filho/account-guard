package com.fabiomartins.accountguard.notification.infrastructure.messaging;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** Local copy of the event published by risk-service. */
public record LoginFlaggedEvent(
        UUID eventId,
        UUID userId,
        String email,
        String deviceId,
        String ipAddress,
        String userAgent,
        Instant occurredAt,
        Set<String> reasons
) {
}

package com.fabiomartins.accountguard.risk.application;

import java.time.Instant;
import java.util.UUID;

public record LoginObservation(
        UUID eventId,
        UUID userId,
        String email,
        String deviceId,
        String ipAddress,
        String userAgent,
        Instant occurredAt
) {
}

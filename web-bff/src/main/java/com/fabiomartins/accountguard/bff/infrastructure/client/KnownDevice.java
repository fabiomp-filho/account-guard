package com.fabiomartins.accountguard.bff.infrastructure.client;

import java.time.Instant;

public record KnownDevice(
        String deviceId,
        String lastIpAddress,
        String lastUserAgent,
        Instant firstSeenAt,
        Instant lastSeenAt
) {
}

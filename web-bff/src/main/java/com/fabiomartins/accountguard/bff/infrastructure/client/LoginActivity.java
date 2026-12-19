package com.fabiomartins.accountguard.bff.infrastructure.client;

import java.time.Instant;
import java.util.Set;

public record LoginActivity(
        String deviceId,
        String ipAddress,
        String userAgent,
        Instant occurredAt,
        String riskLevel,
        Set<String> reasons
) {
}

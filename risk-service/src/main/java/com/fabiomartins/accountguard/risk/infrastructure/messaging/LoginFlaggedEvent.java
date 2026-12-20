package com.fabiomartins.accountguard.risk.infrastructure.messaging;

import com.fabiomartins.accountguard.risk.domain.RiskReason;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Published to {@code risk.login-flagged} for high-risk sign-ins, so the account owner
 * can be told. Keyed by user id.
 */
public record LoginFlaggedEvent(
        UUID eventId,
        UUID userId,
        String email,
        String deviceId,
        String ipAddress,
        String userAgent,
        Instant occurredAt,
        Set<RiskReason> reasons
) {
}

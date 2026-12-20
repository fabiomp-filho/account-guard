package com.fabiomartins.accountguard.notification.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

/** Local copy of the event published by web-bff. */
public record VerificationCodeRequestedEvent(
        UUID eventId,
        String email,
        String displayName,
        String code,
        Instant expiresAt
) {
}

package com.fabiomartins.accountguard.bff.infrastructure.client;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/**
 * Serializable because it is kept in the Redis-backed session during step-up verification.
 */
public record UserProfile(
        UUID id,
        String email,
        String displayName,
        Instant createdAt
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}

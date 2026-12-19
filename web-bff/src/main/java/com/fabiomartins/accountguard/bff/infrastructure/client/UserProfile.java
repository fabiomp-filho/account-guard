package com.fabiomartins.accountguard.bff.infrastructure.client;

import java.time.Instant;
import java.util.UUID;

public record UserProfile(
        UUID id,
        String email,
        String displayName,
        Instant createdAt
) {
}

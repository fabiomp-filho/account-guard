package com.fabiomartins.accountguard.device.infrastructure.token;

import java.time.Instant;
import java.util.UUID;

public record VerifiedDeviceToken(UUID deviceId, Instant issuedAt, boolean signedWithCurrentKey) {
}

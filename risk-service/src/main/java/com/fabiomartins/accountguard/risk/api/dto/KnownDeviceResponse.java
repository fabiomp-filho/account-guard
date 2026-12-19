package com.fabiomartins.accountguard.risk.api.dto;

import com.fabiomartins.accountguard.risk.domain.KnownDevice;

import java.time.Instant;

public record KnownDeviceResponse(
        String deviceId,
        String lastIpAddress,
        String lastUserAgent,
        Instant firstSeenAt,
        Instant lastSeenAt
) {

    public static KnownDeviceResponse from(KnownDevice device) {
        return new KnownDeviceResponse(
                device.getDeviceId(),
                device.getLastIpAddress(),
                device.getLastUserAgent(),
                device.getFirstSeenAt(),
                device.getLastSeenAt());
    }
}

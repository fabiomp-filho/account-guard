package com.fabiomartins.accountguard.bff.api.dto;

import com.fabiomartins.accountguard.bff.infrastructure.client.KnownDevice;

import java.time.Instant;
import java.util.UUID;

/**
 * @param currentDevice whether this is the browser making this request
 */
public record KnownDeviceResponse(
        String deviceId,
        boolean currentDevice,
        String lastIpAddress,
        String lastUserAgent,
        Instant firstSeenAt,
        Instant lastSeenAt
) {

    public static KnownDeviceResponse from(KnownDevice device, UUID currentDeviceId) {
        return new KnownDeviceResponse(
                device.deviceId(),
                device.deviceId().equals(String.valueOf(currentDeviceId)),
                device.lastIpAddress(),
                device.lastUserAgent(),
                device.firstSeenAt(),
                device.lastSeenAt());
    }
}

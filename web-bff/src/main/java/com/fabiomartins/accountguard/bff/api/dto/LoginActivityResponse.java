package com.fabiomartins.accountguard.bff.api.dto;

import com.fabiomartins.accountguard.bff.infrastructure.client.LoginActivity;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * @param currentDevice whether the sign-in came from the browser making this request
 */
public record LoginActivityResponse(
        String deviceId,
        boolean currentDevice,
        String ipAddress,
        String userAgent,
        Instant occurredAt,
        String riskLevel,
        Set<String> reasons
) {

    public static LoginActivityResponse from(LoginActivity login, UUID currentDeviceId) {
        return new LoginActivityResponse(
                login.deviceId(),
                login.deviceId().equals(String.valueOf(currentDeviceId)),
                login.ipAddress(),
                login.userAgent(),
                login.occurredAt(),
                login.riskLevel(),
                login.reasons());
    }
}

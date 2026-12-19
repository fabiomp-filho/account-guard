package com.fabiomartins.accountguard.auth.application;

public record LoginCommand(
        String email,
        String password,
        String deviceId,
        String ipAddress,
        String userAgent
) {
}

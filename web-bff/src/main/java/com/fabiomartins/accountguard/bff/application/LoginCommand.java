package com.fabiomartins.accountguard.bff.application;

public record LoginCommand(
        String email,
        String password,
        String deviceId,
        String clientIp,
        String userAgent
) {
}

package com.fabiomartins.accountguard.bff.application;

/**
 * @param deviceToken signed device token from the cookie, or {@code null}
 */
public record LoginCommand(
        String email,
        String password,
        String deviceToken,
        String clientIp,
        String userAgent
) {
}

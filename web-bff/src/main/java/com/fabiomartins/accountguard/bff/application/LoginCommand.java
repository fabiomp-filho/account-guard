package com.fabiomartins.accountguard.bff.application;

/**
 * @param deviceToken  signed device token from the cookie, or {@code null}
 * @param captchaToken Turnstile token sent by the web app, or {@code null}
 */
public record LoginCommand(
        String email,
        String password,
        String deviceToken,
        String captchaToken,
        String clientIp,
        String userAgent
) {
}

package com.fabiomartins.accountguard.bff.infrastructure.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * @param name   deliberately neutral, so the cookie does not advertise what it is for
 * @param maxAge browsers cap cookie lifetime at about 400 days
 */
@Validated
@ConfigurationProperties(prefix = "account-guard.device-cookie")
public record DeviceCookieProperties(
        @NotBlank String name,
        boolean secure,
        @NotNull Duration maxAge
) {
}

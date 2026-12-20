package com.fabiomartins.accountguard.auth.infrastructure.redis;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Internal tuning of the login throttle. Never exposed in responses.
 */
@Validated
@ConfigurationProperties(prefix = "account-guard.login-protection")
public record LoginProtectionProperties(
        @Min(0) int freeAttempts,
        @NotNull Duration baseDelay,
        @NotNull Duration maxDelay,
        @NotNull Duration maxJitter,
        @NotNull Duration window
) {
}

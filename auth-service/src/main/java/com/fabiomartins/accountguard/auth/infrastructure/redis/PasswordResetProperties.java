package com.fabiomartins.accountguard.auth.infrastructure.redis;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * @param tokenTtl how long a reset link works
 * @param cooldown minimum time between two reset emails to the same address
 */
@Validated
@ConfigurationProperties(prefix = "account-guard.password-reset")
public record PasswordResetProperties(
        @NotNull Duration tokenTtl,
        @NotNull Duration cooldown
) {
}

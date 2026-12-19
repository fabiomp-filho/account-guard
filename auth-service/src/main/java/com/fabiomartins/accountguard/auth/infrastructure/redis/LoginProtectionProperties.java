package com.fabiomartins.accountguard.auth.infrastructure.redis;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "account-guard.login-protection")
public record LoginProtectionProperties(
        @Min(1) int maxFailedAttempts,
        @NotNull Duration lockDuration
) {
}

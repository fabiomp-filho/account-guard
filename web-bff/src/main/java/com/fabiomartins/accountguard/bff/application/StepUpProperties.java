package com.fabiomartins.accountguard.bff.application;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "account-guard.step-up")
public record StepUpProperties(
        @NotNull Duration codeTtl,
        @Min(1) int maxAttempts
) {
}

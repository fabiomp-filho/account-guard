package com.fabiomartins.accountguard.device.application;

import com.fabiomartins.accountguard.device.domain.ReputationRules;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * @param shortWindow      window for failure counters
 * @param longWindow       window for "distinct accounts tried" counters
 * @param accountKeySecret secret used to hash emails before they are counted
 */
@Validated
@ConfigurationProperties(prefix = "account-guard.reputation")
public record ReputationProperties(
        @NotNull Duration shortWindow,
        @NotNull Duration longWindow,
        @NotBlank String accountKeySecret,
        @NotNull ReputationRules rules
) {
}

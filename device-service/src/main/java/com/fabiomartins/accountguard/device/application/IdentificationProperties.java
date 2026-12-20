package com.fabiomartins.accountguard.device.application;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.Set;

/**
 * @param similarityThreshold  share of equal fingerprint components needed to re-identify a device
 * @param minimumSharedSignals components both fingerprints must have before they are compared
 * @param requiredSignals      high-entropy components that must match exactly; without this,
 *                             similar machines on one network (an office) would be merged
 */
@Validated
@ConfigurationProperties(prefix = "account-guard.identification")
public record IdentificationProperties(
        @DecimalMin("0.5") @DecimalMax("1.0") double similarityThreshold,
        @Min(1) int minimumSharedSignals,
        @NotEmpty Set<String> requiredSignals
) {
}

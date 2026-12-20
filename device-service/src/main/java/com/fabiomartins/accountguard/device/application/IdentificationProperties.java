package com.fabiomartins.accountguard.device.application;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param similarityThreshold  share of equal fingerprint components needed to re-identify a device
 * @param minimumSharedSignals components both fingerprints must have before they are compared
 */
@Validated
@ConfigurationProperties(prefix = "account-guard.identification")
public record IdentificationProperties(
        @DecimalMin("0.5") @DecimalMax("1.0") double similarityThreshold,
        @Min(1) int minimumSharedSignals
) {
}

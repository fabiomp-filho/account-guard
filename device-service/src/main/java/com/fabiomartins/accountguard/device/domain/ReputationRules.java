package com.fabiomartins.accountguard.device.domain;

import java.time.Duration;

/**
 * Weights and thresholds of the reputation score. Internal: never exposed to clients.
 */
public record ReputationRules(
        Duration newDeviceAge,
        int newDeviceWeight,
        int reidentifiedWeight,
        int deviceFailureWeight,
        int deviceFailureCap,
        long freeDeviceAccounts,
        int deviceAccountWeight,
        int deviceAccountCap,
        int networkFailureWeight,
        int networkFailureCap,
        long freeNetworkAccounts,
        int networkAccountWeight,
        int networkAccountCap,
        long freeAccountFailures,
        int accountFailureWeight,
        int accountFailureCap,
        int captchaThreshold,
        int stepUpThreshold,
        int thresholdJitter
) {
}

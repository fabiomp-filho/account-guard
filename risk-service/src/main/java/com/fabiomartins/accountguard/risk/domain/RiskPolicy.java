package com.fabiomartins.accountguard.risk.domain;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Pure risk rules, free of framework code so they are trivial to test.
 *
 * <ul>
 *   <li>First login of a user: nothing to compare with, so LOW.</li>
 *   <li>Device never seen for this user: HIGH.</li>
 *   <li>Known device from a different IP address: MEDIUM.</li>
 * </ul>
 */
public final class RiskPolicy {

    private RiskPolicy() {
    }

    public static RiskEvaluation evaluate(Optional<KnownDevice> device, boolean userHasKnownDevices, String ipAddress) {
        Set<RiskReason> reasons = EnumSet.noneOf(RiskReason.class);

        if (device.isEmpty()) {
            if (userHasKnownDevices) {
                reasons.add(RiskReason.NEW_DEVICE);
            }
        } else if (!Objects.equals(device.get().getLastIpAddress(), ipAddress)) {
            reasons.add(RiskReason.IP_ADDRESS_CHANGED);
        }

        return new RiskEvaluation(levelFor(reasons), reasons);
    }

    private static RiskLevel levelFor(Set<RiskReason> reasons) {
        if (reasons.contains(RiskReason.NEW_DEVICE)) {
            return RiskLevel.HIGH;
        }
        if (reasons.contains(RiskReason.IP_ADDRESS_CHANGED)) {
            return RiskLevel.MEDIUM;
        }
        return RiskLevel.LOW;
    }
}

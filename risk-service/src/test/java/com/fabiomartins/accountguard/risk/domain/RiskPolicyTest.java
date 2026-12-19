package com.fabiomartins.accountguard.risk.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RiskPolicyTest {

    private static final String IP = "203.0.113.10";

    @Test
    void firstLoginEverIsLowRisk() {
        RiskEvaluation evaluation = RiskPolicy.evaluate(Optional.empty(), false, IP);

        assertThat(evaluation.level()).isEqualTo(RiskLevel.LOW);
        assertThat(evaluation.reasons()).isEmpty();
    }

    @Test
    void unknownDeviceForExistingUserIsHighRisk() {
        RiskEvaluation evaluation = RiskPolicy.evaluate(Optional.empty(), true, IP);

        assertThat(evaluation.level()).isEqualTo(RiskLevel.HIGH);
        assertThat(evaluation.reasons()).containsExactly(RiskReason.NEW_DEVICE);
    }

    @Test
    void knownDeviceFromNewIpIsMediumRisk() {
        RiskEvaluation evaluation = RiskPolicy.evaluate(Optional.of(device("198.51.100.7")), true, IP);

        assertThat(evaluation.level()).isEqualTo(RiskLevel.MEDIUM);
        assertThat(evaluation.reasons()).containsExactly(RiskReason.IP_ADDRESS_CHANGED);
    }

    @Test
    void knownDeviceFromSameIpIsLowRisk() {
        RiskEvaluation evaluation = RiskPolicy.evaluate(Optional.of(device(IP)), true, IP);

        assertThat(evaluation.level()).isEqualTo(RiskLevel.LOW);
    }

    private static KnownDevice device(String lastIp) {
        return KnownDevice.firstSeen(UUID.randomUUID(), "device-1", lastIp, "JUnit", Instant.now());
    }
}

package com.fabiomartins.accountguard.device.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class ReputationPolicyTest {

    private static final Duration OLD_DEVICE = Duration.ofDays(30);
    private static final ReputationRules RULES = new ReputationRules(
            Duration.ofHours(1), 15, 10,
            8, 40,
            2, 15, 45,
            3, 30,
            5, 5, 30,
            3, 5, 25,
            30, 70, 5);

    private final ReputationPolicy policy = new ReputationPolicy(RULES, new Random(42));

    @Test
    void knownDeviceWithCleanHistoryNeedsNoChallenge() {
        ReputationScore score = policy.score(new ReputationSignals(OLD_DEVICE, false, 0, 1, 0, 1, 0));

        assertThat(score.value()).isZero();
        assertThat(policy.challengeFor(score)).isEqualTo(Challenge.NONE);
    }

    @Test
    void credentialStuffingFromOneDeviceEscalatesToStepUp() {
        ReputationScore score = policy.score(new ReputationSignals(Duration.ZERO, false, 5, 8, 5, 8, 0));

        assertThat(score.reasons()).contains("NEW_DEVICE", "DEVICE_MANY_ACCOUNTS", "DEVICE_FAILURES");
        assertThat(policy.challengeFor(score)).isEqualTo(Challenge.STEP_UP);
    }

    @Test
    void failuresAgainstOneAccountFromManyPlacesAreCounted() {
        ReputationScore score = policy.score(new ReputationSignals(OLD_DEVICE, false, 0, 1, 0, 1, 10));

        assertThat(score.reasons()).containsExactly("ACCOUNT_FAILURES");
        assertThat(score.value()).isEqualTo(25);
    }

    @Test
    void deviceRecoveredWithoutCookieIsNotFullyTrusted() {
        ReputationScore score = policy.score(new ReputationSignals(OLD_DEVICE, true, 0, 1, 0, 1, 0));

        assertThat(score.reasons()).containsExactly("REIDENTIFIED_WITHOUT_COOKIE");
        assertThat(score.value()).isEqualTo(10);
    }

    @Test
    void thresholdsMoveWithinTheConfiguredJitter() {
        ReputationScore belowRange = new ReputationScore(RULES.captchaThreshold() - RULES.thresholdJitter() - 1, List.of());
        ReputationScore aboveRange = new ReputationScore(RULES.captchaThreshold() + RULES.thresholdJitter(), List.of());

        for (int evaluation = 0; evaluation < 100; evaluation++) {
            assertThat(policy.challengeFor(belowRange)).isEqualTo(Challenge.NONE);
            assertThat(policy.challengeFor(aboveRange)).isEqualTo(Challenge.CAPTCHA);
        }
    }
}

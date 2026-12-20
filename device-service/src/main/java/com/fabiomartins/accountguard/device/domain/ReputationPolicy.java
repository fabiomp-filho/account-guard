package com.fabiomartins.accountguard.device.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Pure scoring rules. Thresholds move randomly by a few points on every evaluation,
 * so the exact limits cannot be found by probing.
 */
public final class ReputationPolicy {

    private static final int MAX_SCORE = 100;

    private final ReputationRules rules;
    private final RandomGenerator random;

    public ReputationPolicy(ReputationRules rules, RandomGenerator random) {
        this.rules = rules;
        this.random = random;
    }

    public ReputationScore score(ReputationSignals signals) {
        List<String> reasons = new ArrayList<>();
        int score = 0;

        if (signals.deviceAge().compareTo(rules.newDeviceAge()) < 0) {
            score += rules.newDeviceWeight();
            reasons.add("NEW_DEVICE");
        }
        if (signals.recentlyReidentified()) {
            score += rules.reidentifiedWeight();
            reasons.add("REIDENTIFIED_WITHOUT_COOKIE");
        }
        score += weighted(signals.deviceFailures(), 0, rules.deviceFailureWeight(), rules.deviceFailureCap(),
                "DEVICE_FAILURES", reasons);
        score += weighted(signals.deviceAccounts(), rules.freeDeviceAccounts(), rules.deviceAccountWeight(),
                rules.deviceAccountCap(), "DEVICE_MANY_ACCOUNTS", reasons);
        score += weighted(signals.networkFailures(), 0, rules.networkFailureWeight(), rules.networkFailureCap(),
                "NETWORK_FAILURES", reasons);
        score += weighted(signals.networkAccounts(), rules.freeNetworkAccounts(), rules.networkAccountWeight(),
                rules.networkAccountCap(), "NETWORK_MANY_ACCOUNTS", reasons);
        score += weighted(signals.accountFailures(), rules.freeAccountFailures(), rules.accountFailureWeight(),
                rules.accountFailureCap(), "ACCOUNT_FAILURES", reasons);

        return new ReputationScore(Math.min(score, MAX_SCORE), reasons);
    }

    public Challenge challengeFor(ReputationScore score) {
        if (score.value() >= jittered(rules.stepUpThreshold())) {
            return Challenge.STEP_UP;
        }
        if (score.value() >= jittered(rules.captchaThreshold())) {
            return Challenge.CAPTCHA;
        }
        return Challenge.NONE;
    }

    private int jittered(int threshold) {
        return threshold + random.nextInt(-rules.thresholdJitter(), rules.thresholdJitter() + 1);
    }

    private static int weighted(long count, long free, int weight, int cap, String reason, List<String> reasons) {
        long counted = count - free;
        if (counted <= 0) {
            return 0;
        }
        reasons.add(reason);
        return (int) Math.min(counted * weight, cap);
    }
}

package com.fabiomartins.accountguard.device.domain;

import java.util.List;

/**
 * Score from 0 (trusted) to 100 (hostile) and the rules that contributed. The reasons
 * are for logs and metrics only.
 */
public record ReputationScore(int value, List<String> reasons) {

    public ReputationScore {
        reasons = List.copyOf(reasons);
    }
}

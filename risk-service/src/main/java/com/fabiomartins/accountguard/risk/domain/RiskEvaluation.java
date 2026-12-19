package com.fabiomartins.accountguard.risk.domain;

import java.util.Set;

public record RiskEvaluation(RiskLevel level, Set<RiskReason> reasons) {

    public RiskEvaluation {
        reasons = Set.copyOf(reasons);
    }
}

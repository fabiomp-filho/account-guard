package com.fabiomartins.accountguard.risk.api.dto;

import com.fabiomartins.accountguard.risk.domain.LoginAssessment;
import com.fabiomartins.accountguard.risk.domain.RiskLevel;
import com.fabiomartins.accountguard.risk.domain.RiskReason;

import java.time.Instant;
import java.util.Set;

public record LoginAssessmentResponse(
        String deviceId,
        String ipAddress,
        String userAgent,
        Instant occurredAt,
        RiskLevel riskLevel,
        Set<RiskReason> reasons
) {

    public static LoginAssessmentResponse from(LoginAssessment assessment) {
        return new LoginAssessmentResponse(
                assessment.getDeviceId(),
                assessment.getIpAddress(),
                assessment.getUserAgent(),
                assessment.getOccurredAt(),
                assessment.getRiskLevel(),
                assessment.getReasons());
    }
}

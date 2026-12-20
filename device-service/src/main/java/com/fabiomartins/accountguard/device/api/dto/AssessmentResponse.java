package com.fabiomartins.accountguard.device.api.dto;

import com.fabiomartins.accountguard.device.domain.Challenge;

/** Only the decision; score and reasons stay inside this service. */
public record AssessmentResponse(Challenge challenge) {
}

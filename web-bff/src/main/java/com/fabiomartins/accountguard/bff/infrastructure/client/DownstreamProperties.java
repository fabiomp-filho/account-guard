package com.fabiomartins.accountguard.bff.infrastructure.client;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "account-guard.downstream")
public record DownstreamProperties(
        @NotBlank String authServiceUri,
        @NotBlank String riskServiceUri,
        @NotBlank String deviceServiceUri
) {
}

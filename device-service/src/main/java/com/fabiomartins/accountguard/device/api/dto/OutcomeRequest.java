package com.fabiomartins.accountguard.device.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record OutcomeRequest(
        @NotNull UUID deviceId,
        @NotBlank @Size(max = 64) String ipAddress,
        @NotBlank @Size(max = 254) String email,
        boolean success
) {
}

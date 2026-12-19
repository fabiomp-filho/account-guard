package com.fabiomartins.accountguard.bff.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank String email,
        @NotBlank String password,
        @NotBlank @Size(max = 100) String deviceId
) {
}

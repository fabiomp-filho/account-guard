package com.fabiomartins.accountguard.auth.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordResetConfirmation(
        @NotBlank @Size(max = 128) String token,
        @NotBlank @Size(min = 8, max = 72) String newPassword
) {
}

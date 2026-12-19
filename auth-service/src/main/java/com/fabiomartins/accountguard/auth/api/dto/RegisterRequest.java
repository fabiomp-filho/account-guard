package com.fabiomartins.accountguard.auth.api.dto;

import com.fabiomartins.accountguard.auth.application.RegisterCommand;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 100) String displayName
) {

    public RegisterCommand toCommand() {
        return new RegisterCommand(email, password, displayName);
    }
}

package com.fabiomartins.accountguard.auth.application;

public record RegisterCommand(
        String email,
        String password,
        String displayName
) {
}

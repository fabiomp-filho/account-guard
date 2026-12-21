package com.fabiomartins.accountguard.notification.application;

import java.time.Instant;

public record PasswordResetEmail(String email, String displayName, String resetToken, Instant expiresAt) {
}

package com.fabiomartins.accountguard.notification.application;

import java.time.Instant;

public record VerificationCodeEmail(String email, String displayName, String code, Instant expiresAt) {
}

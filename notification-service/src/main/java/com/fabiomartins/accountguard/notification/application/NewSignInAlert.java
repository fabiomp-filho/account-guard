package com.fabiomartins.accountguard.notification.application;

import java.time.Instant;

public record NewSignInAlert(String email, String ipAddress, String userAgent, Instant occurredAt) {
}

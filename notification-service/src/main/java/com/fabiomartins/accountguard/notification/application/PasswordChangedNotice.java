package com.fabiomartins.accountguard.notification.application;

import java.time.Instant;

public record PasswordChangedNotice(String email, String displayName, Instant occurredAt) {
}

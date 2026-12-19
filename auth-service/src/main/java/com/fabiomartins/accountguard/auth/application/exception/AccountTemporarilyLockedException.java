package com.fabiomartins.accountguard.auth.application.exception;

import java.time.Duration;

public class AccountTemporarilyLockedException extends RuntimeException {

    private final Duration retryAfter;

    public AccountTemporarilyLockedException(Duration retryAfter) {
        super("Too many failed login attempts. Try again later");
        this.retryAfter = retryAfter;
    }

    public Duration getRetryAfter() {
        return retryAfter;
    }
}

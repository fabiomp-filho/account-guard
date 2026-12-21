package com.fabiomartins.accountguard.auth.application.exception;

public class InvalidResetTokenException extends RuntimeException {

    public InvalidResetTokenException() {
        super("The reset link is invalid or has expired");
    }
}

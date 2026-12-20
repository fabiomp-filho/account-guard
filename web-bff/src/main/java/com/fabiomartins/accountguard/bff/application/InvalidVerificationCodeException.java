package com.fabiomartins.accountguard.bff.application;

public class InvalidVerificationCodeException extends RuntimeException {

    public InvalidVerificationCodeException() {
        super("The code is not valid");
    }
}

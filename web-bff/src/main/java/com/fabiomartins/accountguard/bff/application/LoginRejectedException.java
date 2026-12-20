package com.fabiomartins.accountguard.bff.application;

/**
 * Any refused sign-in: wrong password, unknown email or a failed challenge. All of them
 * produce the same answer, so a client cannot tell which defence stopped it.
 */
public class LoginRejectedException extends RuntimeException {

    public LoginRejectedException() {
        super("Invalid email or password");
    }
}

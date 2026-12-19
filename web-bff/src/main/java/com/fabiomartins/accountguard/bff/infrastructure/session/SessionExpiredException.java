package com.fabiomartins.accountguard.bff.infrastructure.session;

public class SessionExpiredException extends RuntimeException {

    public SessionExpiredException() {
        super("Session expired. Sign in again");
    }
}

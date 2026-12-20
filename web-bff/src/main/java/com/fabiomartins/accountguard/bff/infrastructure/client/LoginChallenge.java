package com.fabiomartins.accountguard.bff.infrastructure.client;

/**
 * Decision from device-service on what a login attempt must pass.
 */
public enum LoginChallenge {
    NONE,
    CAPTCHA,
    STEP_UP
}

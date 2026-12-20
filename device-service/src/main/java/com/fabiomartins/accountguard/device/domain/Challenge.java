package com.fabiomartins.accountguard.device.domain;

/**
 * What the edge must ask of the client before trusting a login attempt.
 */
public enum Challenge {
    NONE,
    CAPTCHA,
    STEP_UP
}

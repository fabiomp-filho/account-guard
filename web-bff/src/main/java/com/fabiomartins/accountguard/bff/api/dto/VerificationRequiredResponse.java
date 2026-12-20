package com.fabiomartins.accountguard.bff.api.dto;

/**
 * Sent only after a correct password, when the sign-in still needs the emailed code.
 */
public record VerificationRequiredResponse(boolean verificationRequired) {

    public static VerificationRequiredResponse required() {
        return new VerificationRequiredResponse(true);
    }
}

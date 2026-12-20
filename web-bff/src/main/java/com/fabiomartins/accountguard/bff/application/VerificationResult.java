package com.fabiomartins.accountguard.bff.application;

public sealed interface VerificationResult {

    record Verified(SignedInUser user) implements VerificationResult {
    }

    /** Wrong code; the pending sign-in continues with one attempt less. */
    record WrongCode(PendingSignIn pending) implements VerificationResult {
    }

    /** Expired or out of attempts: the sign-in is discarded and its tokens revoked. */
    record Discarded() implements VerificationResult {
    }
}

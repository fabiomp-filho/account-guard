package com.fabiomartins.accountguard.bff.application;

/**
 * A sign-in either completes, or needs the code emailed to the account owner.
 */
public sealed interface LoginResult {

    record SignedIn(SignedInUser user) implements LoginResult {
    }

    record VerificationRequired(PendingSignIn pending) implements LoginResult {
    }
}

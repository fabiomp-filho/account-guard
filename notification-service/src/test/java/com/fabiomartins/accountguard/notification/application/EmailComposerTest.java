package com.fabiomartins.accountguard.notification.application;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class EmailComposerTest {

    private static final String WEB_APP_URL = "https://account-guard.example";
    private static final Instant EXPIRES_AT = Instant.parse("2026-12-20T18:10:00Z");

    private final EmailComposer composer = new EmailComposer(WEB_APP_URL);

    @Test
    void verificationCodeEmailCarriesCodeAndExpiry() {
        OutgoingEmail email = composer.verificationCode(
                new VerificationCodeEmail("jane@example.com", "Jane", "482913", EXPIRES_AT));

        assertThat(email.to()).isEqualTo("jane@example.com");
        assertThat(email.subject()).contains("482913");
        assertThat(email.body()).contains("Hi Jane").contains("482913").contains("Dec 20, 18:10 UTC");
    }

    @Test
    void newSignInAlertDescribesTheSignIn() {
        OutgoingEmail email = composer.newSignIn(
                new NewSignInAlert("jane@example.com", "187.45.112.9", null, EXPIRES_AT));

        assertThat(email.subject()).isEqualTo("New sign-in to your account");
        assertThat(email.body()).contains("187.45.112.9").contains("Browser:  unknown");
    }

    @Test
    void passwordResetEmailLinksToTheWebApp() {
        OutgoingEmail email = composer.passwordReset(
                new PasswordResetEmail("jane@example.com", "Jane", "abc_123-xyz", EXPIRES_AT));

        assertThat(email.subject()).isEqualTo("Reset your password");
        assertThat(email.body())
                .contains("https://account-guard.example/reset-password?token=abc_123-xyz")
                .contains("Dec 20, 18:10 UTC");
    }

    @Test
    void passwordChangedNoticeSaysEveryDeviceWasSignedOut() {
        OutgoingEmail email = composer.passwordChanged(
                new PasswordChangedNotice("jane@example.com", "Jane", EXPIRES_AT));

        assertThat(email.subject()).isEqualTo("Your password was changed");
        assertThat(email.body()).contains("Hi Jane").contains("signed out");
    }
}

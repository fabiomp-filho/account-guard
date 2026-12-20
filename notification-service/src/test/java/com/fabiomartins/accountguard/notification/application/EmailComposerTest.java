package com.fabiomartins.accountguard.notification.application;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class EmailComposerTest {

    private static final Instant EXPIRES_AT = Instant.parse("2026-12-20T18:10:00Z");

    private final EmailComposer composer = new EmailComposer();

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
}

package com.fabiomartins.accountguard.notification.application;

import org.springframework.stereotype.Component;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Plain-text emails. Short on purpose: they must be read on a phone in seconds.
 */
@Component
public class EmailComposer {

    private static final DateTimeFormatter UTC_TIME = DateTimeFormatter.ofPattern("MMM d, HH:mm 'UTC'").withZone(ZoneOffset.UTC);
    private static final String UNKNOWN = "unknown";

    public OutgoingEmail verificationCode(VerificationCodeEmail request) {
        String body = """
                Hi %s,

                Use this code to finish signing in to account-guard:

                    %s

                It expires at %s.

                If you did not try to sign in, someone knows your password. Change it as soon as possible.
                """.formatted(request.displayName(), request.code(), UTC_TIME.format(request.expiresAt()));
        return new OutgoingEmail(request.email(), "Your sign-in code: " + request.code(), body);
    }

    public OutgoingEmail newSignIn(NewSignInAlert alert) {
        String body = """
                Your account-guard account was signed in to from a device we have not seen before.

                    When:     %s
                    Address:  %s
                    Browser:  %s

                If this was you, no action is needed.
                If it was not, change your password as soon as possible.
                """.formatted(
                UTC_TIME.format(alert.occurredAt()),
                valueOrUnknown(alert.ipAddress()),
                valueOrUnknown(alert.userAgent()));
        return new OutgoingEmail(alert.email(), "New sign-in to your account", body);
    }

    private static String valueOrUnknown(String value) {
        return value == null || value.isBlank() ? UNKNOWN : value;
    }
}

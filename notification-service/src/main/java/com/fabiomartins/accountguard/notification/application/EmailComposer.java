package com.fabiomartins.accountguard.notification.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Plain-text emails. Short on purpose: they must be read on a phone in seconds.
 */
@Component
public class EmailComposer {

    private static final DateTimeFormatter UTC_TIME = DateTimeFormatter.ofPattern("MMM d, HH:mm 'UTC'").withZone(ZoneOffset.UTC);
    private static final String UNKNOWN = "unknown";
    private static final String RESET_PASSWORD_PATH = "/reset-password";
    private static final String RESET_TOKEN_PARAMETER = "token";

    private final String webAppUrl;

    public EmailComposer(@Value("${account-guard.web-app-url}") String webAppUrl) {
        this.webAppUrl = webAppUrl;
    }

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

    public OutgoingEmail passwordReset(PasswordResetEmail request) {
        String link = UriComponentsBuilder.fromUriString(webAppUrl)
                .path(RESET_PASSWORD_PATH)
                .queryParam(RESET_TOKEN_PARAMETER, request.resetToken())
                .toUriString();
        String body = """
                Hi %s,

                Someone asked to reset the password of your account-guard account.
                To choose a new password, open this link:

                    %s

                The link works once and expires at %s.

                If you did not ask for this, ignore this email. Your password has not changed.
                """.formatted(request.displayName(), link, UTC_TIME.format(request.expiresAt()));
        return new OutgoingEmail(request.email(), "Reset your password", body);
    }

    public OutgoingEmail passwordChanged(PasswordChangedNotice notice) {
        String body = """
                Hi %s,

                The password of your account-guard account was changed at %s.
                Every device that was signed in has been signed out.

                If you did not do this, reset your password now from the sign-in page.
                """.formatted(notice.displayName(), UTC_TIME.format(notice.occurredAt()));
        return new OutgoingEmail(notice.email(), "Your password was changed", body);
    }

    private static String valueOrUnknown(String value) {
        return value == null || value.isBlank() ? UNKNOWN : value;
    }
}

package com.fabiomartins.accountguard.notification.contract;

import com.fabiomartins.accountguard.notification.infrastructure.messaging.LoginFlaggedEvent;
import com.fabiomartins.accountguard.notification.infrastructure.messaging.PasswordChangedEvent;
import com.fabiomartins.accountguard.notification.infrastructure.messaging.PasswordResetRequestedEvent;
import com.fabiomartins.accountguard.notification.infrastructure.messaging.VerificationCodeRequestedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.serializer.JsonDeserializer;

import static org.assertj.core.api.Assertions.assertThat;

/** notification-service can read what web-bff, risk-service and auth-service publish. */
class ConsumedEventsContractTest {

    private static final String VERIFICATION_CODE_TOPIC = "notification.verification-code-requested";
    private static final String LOGIN_FLAGGED_TOPIC = "risk.login-flagged";
    private static final String PASSWORD_RESET_REQUESTED_TOPIC = "account.password-reset-requested";
    private static final String PASSWORD_CHANGED_TOPIC = "account.password-changed";

    @Test
    void readsVerificationCodeFromWebBff() {
        try (JsonDeserializer<VerificationCodeRequestedEvent> deserializer =
                     new JsonDeserializer<>(VerificationCodeRequestedEvent.class).ignoreTypeHeaders()) {
            VerificationCodeRequestedEvent event = deserializer.deserialize(
                    VERIFICATION_CODE_TOPIC, EventContract.bytes(VERIFICATION_CODE_TOPIC));

            assertThat(event.email()).isEqualTo("alice@example.com");
            assertThat(event.displayName()).isEqualTo("Alice");
            assertThat(event.code()).isEqualTo("482913");
            assertThat(event.expiresAt()).isNotNull();
        }
    }

    @Test
    void readsLoginFlaggedFromRiskService() {
        try (JsonDeserializer<LoginFlaggedEvent> deserializer =
                     new JsonDeserializer<>(LoginFlaggedEvent.class).ignoreTypeHeaders()) {
            LoginFlaggedEvent event = deserializer.deserialize(LOGIN_FLAGGED_TOPIC, EventContract.bytes(LOGIN_FLAGGED_TOPIC));

            assertThat(event.email()).isEqualTo("alice@example.com");
            assertThat(event.ipAddress()).isEqualTo("187.45.112.9");
            assertThat(event.occurredAt()).isNotNull();
            assertThat(event.reasons()).containsExactly("NEW_DEVICE");
        }
    }

    @Test
    void readsPasswordResetRequestFromAuthService() {
        try (JsonDeserializer<PasswordResetRequestedEvent> deserializer =
                     new JsonDeserializer<>(PasswordResetRequestedEvent.class).ignoreTypeHeaders()) {
            PasswordResetRequestedEvent event = deserializer.deserialize(
                    PASSWORD_RESET_REQUESTED_TOPIC, EventContract.bytes(PASSWORD_RESET_REQUESTED_TOPIC));

            assertThat(event.email()).isEqualTo("alice@example.com");
            assertThat(event.resetToken()).isNotBlank();
            assertThat(event.expiresAt()).isNotNull();
        }
    }

    @Test
    void readsPasswordChangedFromAuthService() {
        try (JsonDeserializer<PasswordChangedEvent> deserializer =
                     new JsonDeserializer<>(PasswordChangedEvent.class).ignoreTypeHeaders()) {
            PasswordChangedEvent event = deserializer.deserialize(
                    PASSWORD_CHANGED_TOPIC, EventContract.bytes(PASSWORD_CHANGED_TOPIC));

            assertThat(event.email()).isEqualTo("alice@example.com");
            assertThat(event.displayName()).isEqualTo("Alice");
            assertThat(event.occurredAt()).isNotNull();
        }
    }
}

package com.fabiomartins.accountguard.auth.contract;

import com.fabiomartins.accountguard.auth.infrastructure.messaging.EventJson;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.PasswordChangedEvent;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.PasswordResetRequestedEvent;
import com.fabiomartins.accountguard.auth.infrastructure.messaging.SessionsRevokedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/** auth-service publishes exactly the account event shapes its consumers test against. */
class AccountEventsContractTest {

    private static final String PASSWORD_CHANGED_TOPIC = "account.password-changed";
    private static final String SESSIONS_REVOKED_TOPIC = "account.sessions-revoked";
    private static final String PASSWORD_RESET_REQUESTED_TOPIC = "account.password-reset-requested";

    @Test
    void passwordChangedMatchesContract() throws IOException {
        assertRoundTrip(PASSWORD_CHANGED_TOPIC, PasswordChangedEvent.class);
    }

    @Test
    void sessionsRevokedMatchesContract() throws IOException {
        assertRoundTrip(SESSIONS_REVOKED_TOPIC, SessionsRevokedEvent.class);
    }

    @Test
    void passwordResetRequestedMatchesContract() throws IOException {
        assertRoundTrip(PASSWORD_RESET_REQUESTED_TOPIC, PasswordResetRequestedEvent.class);
    }

    private static <T> void assertRoundTrip(String topic, Class<T> type) throws IOException {
        T event = EventJson.mapper().readValue(EventContract.bytes(topic), type);

        try (JsonSerializer<T> serializer = EventJson.<T>serializer()) {
            assertThat(EventContract.tree(serializer.serialize(topic, event))).isEqualTo(EventContract.tree(topic));
        }
    }
}

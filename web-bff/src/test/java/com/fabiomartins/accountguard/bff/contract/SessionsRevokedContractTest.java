package com.fabiomartins.accountguard.bff.contract;

import com.fabiomartins.accountguard.bff.infrastructure.messaging.SessionsRevokedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.serializer.JsonDeserializer;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** web-bff can read the sessions-revoked event auth-service publishes. */
class SessionsRevokedContractTest {

    private static final String TOPIC = "account.sessions-revoked";

    @Test
    void readsSessionsRevokedFromAuthService() {
        try (JsonDeserializer<SessionsRevokedEvent> deserializer =
                     new JsonDeserializer<>(SessionsRevokedEvent.class).ignoreTypeHeaders()) {
            SessionsRevokedEvent event = deserializer.deserialize(TOPIC, EventContract.bytes(TOPIC));

            assertThat(event.userId()).isEqualTo(UUID.fromString("6c1b8f8e-3c4e-4c2b-9b0e-5f6d7e8f9a0b"));
            assertThat(event.reason()).isEqualTo("PASSWORD_CHANGED");
        }
    }
}
